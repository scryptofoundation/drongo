package com.sparrowwallet.drongo.psbt;

import com.sparrowwallet.drongo.Coin;
import com.sparrowwallet.drongo.Utils;
import com.sparrowwallet.drongo.protocol.Script;
import com.sparrowwallet.drongo.protocol.Sha256Hash;
import com.sparrowwallet.drongo.protocol.Transaction;
import com.sparrowwallet.drongo.protocol.TransactionInput;
import com.sparrowwallet.drongo.protocol.TransactionOutput;
import com.sparrowwallet.drongo.protocol.VerificationException;
import com.sparrowwallet.drongo.uri.BitcoinURI;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The largest amount a transaction may carry is each chain's own (MAX_MONEY in its amount.h), not Litecoin's 84 million for all of them.
 * A Dogecoin payment from a large holder routinely leaves change of more than 84 million DOGE in the same transaction.
 */
public class CoinAmountBoundTest {
    private static final long COIN = Transaction.SATOSHIS_PER_BITCOIN;
    private static final Script P2PKH_SCRIPT = new Script(Utils.hexToBytes("76a914000000000000000000000000000000000000000088ac"));

    @Test
    public void aDogecoinPreviousTransactionWithAnOutputOverLitecoinsLimitLoads() throws Exception {
        byte[] psbt = spendOf(84_000_001L * COIN);

        PSBT loaded = scoped(Coin.DOGECOIN, () -> new PSBT(psbt, false));
        Assertions.assertEquals(84_000_001L * COIN, loaded.getPsbtInputs().getFirst().getNonWitnessUtxo().getOutputs().getFirst().getValue());
    }

    @Test
    public void aDogecoinPreviousTransactionWhoseOutputsTotalOverLitecoinsLimitLoads() throws Exception {
        byte[] psbt = spendOf(50_000_000L * COIN, 40_000_000L * COIN);

        PSBT loaded = scoped(Coin.DOGECOIN, () -> new PSBT(psbt, false));
        Assertions.assertEquals(2, loaded.getPsbtInputs().getFirst().getNonWitnessUtxo().getOutputs().size());
    }

    @Test
    public void theSameTransactionIsStillRefusedOnLitecoin() {
        byte[] psbt = spendOf(84_000_001L * COIN);

        Exception e = Assertions.assertThrows(PSBTParseException.class, () -> scoped(Coin.LITECOIN, () -> new PSBT(psbt, false)));
        Assertions.assertInstanceOf(VerificationException.ExcessiveValue.class, e.getCause());
    }

    @Test
    public void aDogecoinAmountOverDogecoinsOwnLimitIsRefused() {
        byte[] psbt = spendOf(10_000_000_001L * COIN);

        Exception e = Assertions.assertThrows(PSBTParseException.class, () -> scoped(Coin.DOGECOIN, () -> new PSBT(psbt, false)));
        Assertions.assertInstanceOf(VerificationException.ExcessiveValue.class, e.getCause());
    }

    @Test
    public void eachCoinVerifiesUpToItsOwnLimitAndNoFurther() throws Exception {
        for(Coin coin : Coin.values()) {
            long limit = coin.getMaxMoney() * COIN;
            scoped(coin, () -> {
                Assertions.assertDoesNotThrow(() -> payment(limit).verify(), coin + " must accept its own limit");
                Assertions.assertThrows(VerificationException.ExcessiveValue.class, () -> payment(limit + 1).verify(), coin + " must refuse more than its own limit");
                return null;
            });
        }
    }

    @Test
    public void theLimitsAreThoseOfEachChain() {
        //MAX_MONEY in src/amount.h of dogecoin/dogecoin, pepecoinppc/pepecoin and dingocoin/dingocoin, src/consensus/amount.h of Nintondo/bellscoinV3
        Assertions.assertEquals(84_000_000L, Coin.LITECOIN.getMaxMoney());
        Assertions.assertEquals(10_000_000_000L, Coin.DOGECOIN.getMaxMoney());
        Assertions.assertEquals(10_000_000_000L, Coin.PEPECOIN.getMaxMoney());
        Assertions.assertEquals(10_000_000_000L, Coin.DINGOCOIN.getMaxMoney());
        Assertions.assertEquals(500_000_000L, Coin.BELLSCOIN.getMaxMoney());
        //Luckycoin's own limit is 20 million and Junkcoin's 54 million. They keep the 84 million they had here: nothing that loaded before is refused now
        Assertions.assertEquals(84_000_000L, Coin.LUCKYCOIN.getMaxMoney());
        Assertions.assertEquals(84_000_000L, Coin.JUNKCOIN.getMaxMoney());
    }

    @Test
    public void aDogecoinPaymentRequestOverLitecoinsLimitIsRead() throws Exception {
        BitcoinURI uri = scoped(Coin.DOGECOIN, () -> new BitcoinURI("dogecoin:DH5yaieqoZN36fDVciNyRueRGvGLR3mr7L?amount=100000000"));
        Assertions.assertEquals(100_000_000L * COIN, uri.getAmount());
    }

    @Test
    public void aDogecoinSpendPayingMoreThanLitecoinsLimitLoadsInBothPsbtVersions() throws Exception {
        //The change of a large holder: the amount is in the transaction being signed, not only in the one before it
        for(int version : new int[] {0, 2}) {
            byte[] psbt = spend(version, 90_000_000L * COIN, 100_000_000L * COIN);

            PSBT loaded = scoped(Coin.DOGECOIN, () -> new PSBT(psbt, false));
            Assertions.assertEquals(90_000_000L * COIN, loaded.getTransaction().getOutputs().getFirst().getValue(), "PSBT version " + version);
        }
    }

    @Test
    public void theSameSpendIsStillRefusedOnLitecoinInBothPsbtVersions() {
        for(int version : new int[] {0, 2}) {
            byte[] psbt = spend(version, 90_000_000L * COIN, 100_000_000L * COIN);

            Assertions.assertThrows(PSBTParseException.class, () -> scoped(Coin.LITECOIN, () -> new PSBT(psbt, false)), "PSBT version " + version);
        }
    }

    @Test
    public void aBellscoinSegwitCoinOverLitecoinsLimitLoads() throws Exception {
        //Bellscoin has segwit, so its previous output can come alone, without the transaction around it
        Script p2wpkh = new Script(Utils.hexToBytes("00140000000000000000000000000000000000000000"));
        byte[] psbt = scopedUnchecked(Coin.BELLSCOIN, () -> {
            PSBT built = new PSBT(payment(12345L));
            built.getPsbtInputs().getFirst().setWitnessUtxo(new TransactionOutput(null, 100_000_000L * COIN, p2wpkh));
            return built.serialize();
        });

        PSBT loaded = scoped(Coin.BELLSCOIN, () -> new PSBT(psbt, false));
        Assertions.assertEquals(100_000_000L * COIN, loaded.getPsbtInputs().getFirst().getWitnessUtxo().getValue());
        Assertions.assertThrows(PSBTParseException.class, () -> scoped(Coin.LITECOIN, () -> new PSBT(psbt, false)));
    }

    @Test
    public void aTransactionIsVerifiedOnAThreadWithNoCoinScope() throws Exception {
        //Verifying a transaction asked for no coin before the limit became the coin's. Off the foreground thread, where the packaged app
        //refuses to guess the coin, the limit goes by the coin in front: it is a sanity check, and no address is derived from it
        Coin.set(Coin.DOGECOIN);
        Coin.setForegroundThread(Thread.currentThread());
        Coin.setStrictScoping(true);
        try {
            AtomicReference<Throwable> thrown = new AtomicReference<>();
            Thread thread = new Thread(() -> {
                try {
                    payment(90_000_000L * COIN).verify();
                } catch(Throwable t) {
                    thrown.set(t);
                }
            }, "coin-amount-bound-test");
            thread.start();
            thread.join();

            Assertions.assertNull(thrown.get(), "Verifying on an unscoped thread must not fail for want of a coin scope");
        } finally {
            Coin.setStrictScoping(false);
            Coin.setForegroundThread(null);
            Coin.set(Coin.LITECOIN);
        }
    }
    /** A PSBT spending the first output of a previous transaction that pays the given amounts. */
    private static byte[] spendOf(long... previousOutputValues) {
        return spend(0, 12345L, previousOutputValues);
    }

    private static byte[] spend(int psbtVersion, long spendOutputValue, long... previousOutputValues) {
        //Built under Dogecoin, which allows every amount used here. What is under test is the reading
        return scopedUnchecked(Coin.DOGECOIN, () -> {
            Transaction previous = new Transaction();
            previous.setVersion(1);
            previous.addInput(Sha256Hash.wrap(Utils.hexToBytes("bb00000000000000000000000000000000000000000000000000000000000022")), 0, new Script(new byte[0]));
            for(long value : previousOutputValues) {
                previous.addOutput(value, P2PKH_SCRIPT);
            }

            Transaction spend = new Transaction();
            spend.setVersion(1);
            TransactionInput input = spend.addInput(previous.getTxId(), 0, new Script(new byte[0]));
            input.setSequenceNumber(0xfffffffdL);
            spend.addOutput(spendOutputValue, P2PKH_SCRIPT);

            PSBT psbt = new PSBT(spend);
            psbt.getPsbtInputs().getFirst().setNonWitnessUtxo(previous);
            psbt.convertVersion(psbtVersion);
            return psbt.serialize();
        });
    }

    private static Transaction payment(long value) {
        Transaction tx = new Transaction();
        tx.addInput(Sha256Hash.wrap(Utils.hexToBytes("bb00000000000000000000000000000000000000000000000000000000000022")), 0, new Script(new byte[0]));
        tx.addOutput(value, P2PKH_SCRIPT);
        return tx;
    }

    private interface Work<T> {
        T run() throws Exception;
    }

    private static <T> T scoped(Coin coin, Work<T> work) throws Exception {
        Coin previous = Coin.beginScope(coin);
        try {
            return work.run();
        } finally {
            Coin.endScope(previous);
        }
    }

    private static <T> T scopedUnchecked(Coin coin, Work<T> work) {
        try {
            return scoped(coin, work);
        } catch(Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
