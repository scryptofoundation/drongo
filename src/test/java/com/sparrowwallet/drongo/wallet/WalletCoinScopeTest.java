package com.sparrowwallet.drongo.wallet;

import com.sparrowwallet.drongo.Coin;
import com.sparrowwallet.drongo.KeyDerivation;
import com.sparrowwallet.drongo.KeyPurpose;
import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.policy.Policy;
import com.sparrowwallet.drongo.policy.PolicyType;
import com.sparrowwallet.drongo.protocol.ScriptType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A wallet's default derivation paths carry its coin's SLIP-44 type, and only mainnet asks for the coin to build them. So the checks of
 * a wallet's own derivation must run under the wallet's coin: a background thread has no coin of its own, and the focused coin is not
 * always this wallet's.
 */
public class WalletCoinScopeTest {
    private static final List<String> WORDS = List.of("abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about".split(" "));

    @BeforeEach
    public void mainnetOnly() {
        Assertions.assertEquals(Network.MAINNET, Network.get(), "only mainnet asks for the coin when it builds a default derivation path");
    }

    @AfterEach
    public void resetScoping() {
        Coin.setStrictScoping(false);
        Coin.setForegroundThread(null);
    }

    private static Wallet seedWallet(Coin coin, Coin ownCoin, ScriptType scriptType, String derivationPath) throws Exception {
        Coin previous = Coin.beginScope(coin);
        try {
            DeterministicSeed seed = new DeterministicSeed(new ArrayList<>(WORDS), "", 0, DeterministicSeed.Type.BIP39);
            Wallet wallet = new Wallet(coin.getName());
            wallet.setCoin(ownCoin);
            wallet.setPolicyType(PolicyType.SINGLE_HD);
            wallet.setScriptType(scriptType);
            wallet.getKeystores().add(Keystore.fromSeed(seed, PolicyType.SINGLE_HD, KeyDerivation.parsePath(derivationPath)));
            wallet.setDefaultPolicy(Policy.getPolicy(PolicyType.SINGLE_HD, scriptType, wallet.getKeystores(), 1));
            return wallet;
        } finally {
            Coin.endScope(previous);
        }
    }

    //Runs the work on a plain thread under strict scoping, as a background task of the app runs it, and hands back what it returned or threw
    private static <T> T onAThreadWithNoCoin(Callable<T> work) throws Throwable {
        Coin.setForegroundThread(Thread.currentThread());
        Coin.setStrictScoping(true);

        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        AtomicReference<Coin> leftBehind = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try {
                result.set(work.call());
            } catch(Throwable t) {
                thrown.set(t);
            }
            leftBehind.set(Coin.getScoped());
        }, "wallet-coin-scope-test");
        worker.start();
        worker.join();

        if(thrown.get() != null) {
            throw thrown.get();
        }
        Assertions.assertNull(leftBehind.get(), "the scope must not outlive the call: a pooled thread would carry it into the next task");
        return result.get();
    }

    @Test
    public void aWalletIsCheckedOnAThreadThatHasNoCoinOfItsOwn() throws Throwable {
        Wallet wallet = seedWallet(Coin.DOGECOIN, Coin.DOGECOIN, ScriptType.P2PKH, "m/44'/3'/1'");

        Assertions.assertTrue(onAThreadWithNoCoin(wallet::isValid));
        Assertions.assertEquals(1, onAThreadWithNoCoin(wallet::getAccountIndex));
        Assertions.assertEquals(StandardAccount.ACCOUNT_1, onAThreadWithNoCoin(wallet::getStandardAccountType));
        Assertions.assertEquals(Optional.empty(), onAThreadWithNoCoin(() -> wallet.getOtherScriptTypeMatchingDerivation("m/44'/3'/1'")));
        Assertions.assertFalse(onAThreadWithNoCoin(() -> wallet.derivationMatchesAnotherNetwork("m/44'/3'/1'")));
        //The way the Send screen reached the check: looking up the wallet's nodes
        Assertions.assertNotNull(onAThreadWithNoCoin(() -> wallet.getNode(KeyPurpose.RECEIVE)));
    }

    @Test
    public void aWalletIsCheckedUnderItsOwnCoinWhateverIsFocused() throws Exception {
        //The native segwit path under a legacy script type, the mismatch the check exists to catch. Luckycoin, because on mainnet the
        //check compares against coin type 0 and so only ever fires for the coins that use it
        Wallet wallet = seedWallet(Coin.LUCKYCOIN, Coin.LUCKYCOIN, ScriptType.P2PKH, "m/84'/0'/0'");

        Coin focused = Coin.beginScope(Coin.LITECOIN);
        try {
            Assertions.assertEquals(Optional.of(ScriptType.P2WPKH), wallet.getOtherScriptTypeMatchingDerivation("m/84'/0'/0'"));
            Assertions.assertFalse(wallet.isValid());
            Assertions.assertThrows(InvalidWalletException.class, wallet::checkWallet);
            Assertions.assertEquals(Coin.LITECOIN, Coin.getScoped(), "the caller's own scope comes back afterwards");
        } finally {
            Coin.endScope(focused);
        }
    }

    @Test
    public void aChildWalletIsDerivedOnAThreadThatHasNoCoinOfItsOwn() throws Throwable {
        Wallet master = seedWallet(Coin.DOGECOIN, Coin.DOGECOIN, ScriptType.P2PKH, "m/44'/3'/0'");

        //As account discovery does it, on a background thread
        Wallet child = onAThreadWithNoCoin(() -> master.addChildWallet(StandardAccount.ACCOUNT_1));
        Assertions.assertEquals("m/44'/3'/1'", child.getKeystores().getFirst().getKeyDerivation().getDerivationPath());
        Assertions.assertEquals(Coin.DOGECOIN, child.getCoin());
    }

    @Test
    public void aWalletWithNoCoinFollowsTheCallersScope() throws Throwable {
        //Wallets saved before coins were recorded have none, and follow the focused coin on the UI thread
        Wallet wallet = seedWallet(Coin.LITECOIN, null, ScriptType.P2WPKH, "m/84'/2'/0'");

        Coin scope = Coin.beginScope(Coin.LITECOIN);
        try {
            Assertions.assertTrue(wallet.isValid());
            Assertions.assertEquals(0, wallet.getAccountIndex());
        } finally {
            Coin.endScope(scope);
        }

        //Off the UI thread nothing says which coin that is, so on mainnet, where the path depends on it, the check refuses to guess
        Assertions.assertThrows(IllegalStateException.class, () -> onAThreadWithNoCoin(wallet::isValid));
    }

    /** A test network's paths do not depend on the coin, so there a wallet with no coin is checked on any thread, as it always was. */
    @Test
    public void aWalletWithNoCoinIsStillCheckedOnATestNetworkWithoutAScope() throws Throwable {
        Network previous = Network.get();
        Network.set(Network.TESTNET);
        try {
            Wallet wallet = seedWallet(Coin.LITECOIN, null, ScriptType.P2WPKH, "m/84'/1'/0'");
            //The app checks a wallet when it opens it, on the UI thread. That is also the one time a seed is compared with its key,
            //which needs the coin on every network
            Coin focused = Coin.beginScope(Coin.LITECOIN);
            try {
                Assertions.assertTrue(wallet.isValid());
            } finally {
                Coin.endScope(focused);
            }
            Assertions.assertTrue(onAThreadWithNoCoin(wallet::isValid));
            Assertions.assertEquals(0, onAThreadWithNoCoin(wallet::getAccountIndex));
            Assertions.assertNotNull(onAThreadWithNoCoin(() -> wallet.getNode(KeyPurpose.RECEIVE)));
        } finally {
            Network.set(previous);
        }
    }
}
