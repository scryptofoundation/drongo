package com.sparrowwallet.drongo.crypto;

import com.sparrowwallet.drongo.Coin;
import com.sparrowwallet.drongo.ExtendedKey;
import com.sparrowwallet.drongo.KeyDerivation;
import com.sparrowwallet.drongo.policy.PolicyType;
import com.sparrowwallet.drongo.protocol.ScriptType;
import com.sparrowwallet.drongo.wallet.DeterministicSeed;
import com.sparrowwallet.drongo.wallet.Keystore;
import org.junit.jupiter.api.Test;

import java.security.SignatureException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Each coin's node signs a message under its own header. The signatures here were made by Trezor firmware 2.9.0 (its
 * emulator, T2T1) from the public SLIP-14 test seed, at the first receive key of each account, on 2026-12-07.
 */
public class SignedMessageHeaderTest {
    private static final String MNEMONIC = "all all all all all all all all all all all all";
    private static final String MESSAGE = "Sparrow-Scrypt emulator test";

    @Test
    public void trezorLitecoinSignaturesVerifyUnderLitecoinsHeader() throws Exception {
        String header = Coin.LITECOIN.getSignedMessageHeader();
        firstKey("m/44'/2'/0'").verifyMessage(MESSAGE, "H/VBi7cpOzqFIKboAOZihDRi7S9FTZ0qPSOW+uxypjqoCVZitKlPYW7pearCW7Ii9k6Ll813cvqjziT36jLO7tM=", header);
        firstKey("m/49'/2'/0'").verifyMessage(MESSAGE, "IyNZ6SPChp8ti2bs8n8UMiVoYE4CxquPCAvt5vDuzQPgdF0PlFlU5y47XuAhCS1DqhQzD0gZY9TnnQz6/6gwX8A=", header);
        firstKey("m/84'/2'/0'").verifyMessage(MESSAGE, "J65XfiSMdYuHOs18JXjwztBh9PIPX5ACERc2pzdmYpBXWyAJMb828KctM7OjPlj7M/oStHC0NKiXLBrgNdzh4vo=", header);
    }

    @Test
    public void trezorDogecoinSignatureVerifiesUnderDogecoinsHeader() throws Exception {
        firstKey("m/44'/3'/0'").verifyMessage(MESSAGE, "IIR7N2h5IetvexIY1vpXSm3Pf8Hmiw9TKnIU1v+yQKHhIMs0OSEjzPGBphHKDPEAYG1qpA2f0B3lNQF3v3TFYH0=", Coin.DOGECOIN.getSignedMessageHeader());
    }

    @Test
    public void aSignatureDoesNotVerifyUnderAnotherHeader() throws Exception {
        ECKey key = firstKey("m/44'/2'/0'");
        String signature = "H/VBi7cpOzqFIKboAOZihDRi7S9FTZ0qPSOW+uxypjqoCVZitKlPYW7pearCW7Ii9k6Ll813cvqjziT36jLO7tM=";
        assertThrows(SignatureException.class, () -> key.verifyMessage(MESSAGE, signature));
        assertThrows(SignatureException.class, () -> key.verifyMessage(MESSAGE, signature, Coin.DOGECOIN.getSignedMessageHeader()));
    }

    @Test
    public void signingUnderACoinsHeaderRoundTrips() throws Exception {
        DeterministicSeed seed = new DeterministicSeed(MNEMONIC, "", 0, DeterministicSeed.Type.BIP39);
        Keystore keystore = Keystore.fromSeed(seed, PolicyType.SINGLE_HD, KeyDerivation.parsePath("m/44'/2'/0'"));
        ECKey privKey = keystore.getExtendedPrivateKey().getKey(List.of(keystore.getExtendedPrivateKey().getKeyChildNumber(), new ChildNumber(0), new ChildNumber(0)));
        for(Coin coin : Coin.values()) {
            String signature = privKey.signMessage(MESSAGE, ScriptType.P2PKH, coin.getSignedMessageHeader());
            ECKey.fromPublicOnly(privKey.getPubKey()).verifyMessage(MESSAGE, signature, coin.getSignedMessageHeader());
        }
        String underLitecoin = privKey.signMessage(MESSAGE, ScriptType.P2PKH, Coin.LITECOIN.getSignedMessageHeader());
        assertThrows(SignatureException.class, () -> ECKey.fromPublicOnly(privKey.getPubKey()).verifyMessage(MESSAGE, underLitecoin));
    }

    @Test
    public void headersAreThoseOfEachCoinsNode() {
        assertEquals("Litecoin Signed Message:\n", Coin.LITECOIN.getSignedMessageHeader());
        assertEquals("Dogecoin Signed Message:\n", Coin.DOGECOIN.getSignedMessageHeader());
        assertEquals("Pepecoin Signed Message:\n", Coin.PEPECOIN.getSignedMessageHeader());
        assertEquals("Luckycoin Signed Message:\n", Coin.LUCKYCOIN.getSignedMessageHeader());
        assertEquals("Bells Signed Message:\n", Coin.BELLSCOIN.getSignedMessageHeader());
        assertEquals("Dingocoin Signed Message:\n", Coin.DINGOCOIN.getSignedMessageHeader());
        assertEquals("Junkcoin Signed Message:\n", Coin.JUNKCOIN.getSignedMessageHeader());
    }

    private static ECKey firstKey(String accountPath) throws Exception {
        DeterministicSeed seed = new DeterministicSeed(MNEMONIC, "", 0, DeterministicSeed.Type.BIP39);
        ExtendedKey xpub = Keystore.fromSeed(seed, PolicyType.SINGLE_HD, KeyDerivation.parsePath(accountPath)).getExtendedPublicKey();
        return xpub.getKey(List.of(xpub.getKeyChildNumber(), new ChildNumber(0), new ChildNumber(0)));
    }
}
