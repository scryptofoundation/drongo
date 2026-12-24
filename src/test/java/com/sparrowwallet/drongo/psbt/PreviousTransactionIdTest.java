package com.sparrowwallet.drongo.psbt;

import com.sparrowwallet.drongo.Utils;
import com.sparrowwallet.drongo.protocol.Script;
import com.sparrowwallet.drongo.protocol.Sha256Hash;
import com.sparrowwallet.drongo.protocol.Transaction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.function.IntFunction;
import java.util.stream.IntStream;

/** The previous transaction in a PSBT is the one the input names, by its content. */
public class PreviousTransactionIdTest {
    private static final Script SCRIPT = new Script(Utils.hexToBytes("76a914000000000000000000000000000000000000000088ac"));
    private static final Transaction REAL = payment(true, 5_000L);
    private static final int[] VERSIONS = {0, 2};

    private static Transaction payment(boolean ownInput, long... values) {
        Transaction transaction = new Transaction();
        if(ownInput) {
            transaction.addInput(Sha256Hash.of(new byte[] {1}), 0, new Script(new byte[0]));
        }
        for(long value : values) {
            transaction.addOutput(value, SCRIPT);
        }
        return transaction;
    }

    /** A PSBT that spends the first output of the real transaction, with the given previous transaction. */
    private static byte[] spend(Transaction previous, int version) {
        Transaction spend = new Transaction();
        spend.addInput(REAL.getTxId(), 0, new Script(new byte[0]));
        spend.addOutput(1_000L, SCRIPT);
        PSBT psbt = new PSBT(spend);
        psbt.getPsbtInputs().getFirst().setNonWitnessUtxo(previous);
        psbt.convertVersion(version);
        return psbt.serialize();
    }

    /** Such an input is not written, so its index is put in afterwards. */
    private static byte[] spendWithMwebInput(Transaction previous, int version) {
        previous.addInput(REAL.getTxId(), 0x7ffffffeL, new Script(new byte[0]));
        String hash = Utils.bytesToHex(REAL.getTxId().getReversedBytes());
        String hex = Utils.bytesToHex(spend(previous, version));
        Assertions.assertEquals(hex.indexOf(hash + "feffff7f"), hex.lastIndexOf(hash + "feffff7f"));
        Assertions.assertTrue(hex.contains(hash + "feffff7f"));
        return Utils.hexToBytes(hex.replace(hash + "feffff7f", hash + "ffffffff"));
    }

    private static void assertRefused(IntFunction<byte[]> psbt) {
        Assertions.assertAll(IntStream.of(VERSIONS).mapToObj(version ->
                () -> Assertions.assertThrows(PSBTParseException.class, () -> new PSBT(psbt.apply(version), false), "version " + version)));
    }

    @Test
    public void thePreviousTransactionIsRead() throws Exception {
        for(int version : VERSIONS) {
            PSBT psbt = new PSBT(spend(payment(true, 5_000L), version), false);
            Assertions.assertEquals(5_000L, psbt.getPsbtInputs().getFirst().getUtxo().getValue(), "version " + version);
        }
    }

    @Test
    public void anotherTransactionIsRefused() {
        assertRefused(version -> spend(payment(true, 2_000L), version));
    }

    @Test
    public void anotherTransactionWithAnMwebInputIsRefused() {
        assertRefused(version -> spendWithMwebInput(payment(false, 2_000L), version));
    }

    @Test
    public void anMwebInputBesideAnotherInputIsRefused() {
        assertRefused(version -> spendWithMwebInput(payment(true, 2_000L, 3_000L), version));
    }

    @Test
    public void anMwebInputIsNotWritten() {
        for(int version : VERSIONS) {
            Transaction previous = payment(true, 5_000L);
            previous.setMwebTxId(REAL.getTxId());
            byte[] psbt = spend(previous, version);
            Assertions.assertFalse(Utils.bytesToHex(psbt).contains(Utils.bytesToHex(REAL.getTxId().getReversedBytes()) + "ffffffff"), "version " + version);
            Assertions.assertEquals(5_000L, Assertions.assertDoesNotThrow(() -> new PSBT(psbt, false)).getPsbtInputs().getFirst().getUtxo().getValue());
        }
    }
}
