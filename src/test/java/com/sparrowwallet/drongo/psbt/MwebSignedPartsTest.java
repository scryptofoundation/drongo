package com.sparrowwallet.drongo.psbt;

import com.sparrowwallet.drongo.Utils;
import com.sparrowwallet.drongo.protocol.Script;
import com.sparrowwallet.drongo.protocol.Sha256Hash;
import com.sparrowwallet.drongo.protocol.Transaction;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * An MWEB signer leaves an output that is already signed as it is, and builds the transaction from that output's commitment. The amount and
 * the address beside it in the PSBT are not part of what was signed, so a PSBT that arrives with an output signed elsewhere can show one
 * payment and make another. These PSBTs are built by hand: the fields only have to be well formed, since nothing here checks a signature.
 */
public class MwebSignedPartsTest {
    private static final String PUBKEY_1 = "0279be667ef9dcbbac55a06295ce870b07029bfcdb2dce28d959f2815b16f81798";
    private static final String PUBKEY_2 = "02c6047f9441ed7d6d3045406e95c07cd85c778e4b8cef3ca7abac09b95c709ee5";
    private static final String PUBKEY_3 = "02f9308a019258c31049344f85f89d5229b531c845836f99b08601f113bce036f9";
    private static final String OWN_ADDRESS = PUBKEY_1 + PUBKEY_2;
    private static final String COMMIT = "08" + "11".repeat(32);
    private static final String SIGNATURE = "01".repeat(64);

    @Test
    public void anMwebPsbtYetToBeSignedHasNoSignedParts() throws PSBTParseException {
        PSBT psbt = parse(List.of(mwebInput()), List.of(unsignedOutput(10_000L, OWN_ADDRESS), unsignedOutput(89_000L, PUBKEY_2 + PUBKEY_3)), List.of(unsignedKernel()));

        Assertions.assertFalse(psbt.hasSignedMwebParts());
        Assertions.assertEquals(2, psbt.getPsbtOutputs().size());
        Assertions.assertNotNull(psbt.getPsbtOutputs().getFirst().getMwebStealthAddress());
    }

    @Test
    public void aPsbtWithoutMwebHasNoSignedParts() throws PSBTParseException {
        PSBT psbt = parse(List.of(transparentInput()), List.of(transparentOutput(10_000L)), List.of());

        Assertions.assertFalse(psbt.hasSignedMwebParts());
    }

    @Test
    public void anOutputSignedBeforeItArrivedIsReported() throws PSBTParseException {
        PSBT psbt = parse(List.of(mwebInput()), List.of(unsignedOutput(10_000L, PUBKEY_2 + PUBKEY_3), signedOutput(10_000L, null)), List.of(unsignedKernel()));

        Assertions.assertTrue(psbt.hasSignedMwebParts());
    }

    @Test
    public void aKernelSignedBeforeItArrivedIsReported() throws PSBTParseException {
        PSBT psbt = parse(List.of(mwebInput()), List.of(unsignedOutput(10_000L, OWN_ADDRESS)), List.of(signedKernel()));

        Assertions.assertTrue(psbt.hasSignedMwebParts());
    }

    @Test
    public void aPegInWhoseMwebSideIsAlreadySignedIsReported() throws PSBTParseException {
        //Only the inputs on the main chain are left to sign, so the MWEB signer is never asked and cannot be what refuses
        PSBT psbt = parse(List.of(transparentInput()), List.of(signedOutput(100_000L, null)), List.of(signedKernel()));

        Assertions.assertTrue(psbt.hasSignedMwebParts());
    }

    @Test
    public void aSignedOutputCarryingAnAddressIsRefused() {
        //The address would be shown as where the output pays, and here it claims the wallet's own change address. No writer puts an address
        //beside a signed output, so one that arrives like this was made to mislead
        byte[] bytes = serialize(List.of(mwebInput()), List.of(unsignedOutput(10_000L, PUBKEY_2 + PUBKEY_3), signedOutput(89_000L, OWN_ADDRESS)), List.of(unsignedKernel()));

        PSBTParseException e = Assertions.assertThrows(PSBTParseException.class, () -> new PSBT(bytes, false));
        Assertions.assertEquals("PSBT_OUT_MWEB_STEALTH_ADDRESS is not allowed on a signed MWEB output", e.getMessage());
    }

    @Test
    public void aSignedOutputStillHasNoAddressOnceWrittenAndReadAgain() throws PSBTParseException {
        PSBT psbt = parse(List.of(mwebInput()), List.of(signedOutput(10_000L, null)), List.of(signedKernel()));
        PSBT reread = new PSBT(psbt.serialize(), false);

        Assertions.assertTrue(reread.hasSignedMwebParts());
        Assertions.assertNull(reread.getPsbtOutputs().getFirst().getMwebStealthAddress());
    }

    @Test
    public void anMwebPsbtWithAPreviousTransactionIsWrittenAndReadAgain() throws PSBTParseException {
        Transaction previous = new Transaction();
        previous.addInput(Sha256Hash.of(new byte[] {1}), 0, new Script(new byte[0]));
        previous.addOutput(101_000L, new Script(Utils.hexToBytes("0014" + "33".repeat(20))));
        byte[] input = map(
                entry(PSBTInput.PSBT_IN_NON_WITNESS_UTXO, Utils.bytesToHex(previous.bitcoinSerialize())),
                entry(PSBTInput.PSBT_IN_PREVIOUS_TXID, Utils.bytesToHex(previous.getTxId().getReversedBytes())),
                entry(PSBTInput.PSBT_IN_OUTPUT_INDEX, "00000000"));
        PSBT psbt = parse(List.of(input, mwebInput()), List.of(unsignedOutput(10_000L, OWN_ADDRESS)), List.of(unsignedKernel()));
        PSBT reread = new PSBT(psbt.serialize(), false);

        Assertions.assertEquals(2, reread.getPsbtInputs().size());
        Assertions.assertEquals(101_000L, reread.getPsbtInputs().getFirst().getUtxo().getValue());
        Assertions.assertEquals(psbt.getFee(), reread.getFee());
        Assertions.assertArrayEquals(psbt.serialize(), reread.serialize());
    }

    private static PSBT parse(List<byte[]> inputs, List<byte[]> outputs, List<byte[]> kernels) throws PSBTParseException {
        return new PSBT(serialize(inputs, outputs, kernels), false);
    }

    private static byte[] serialize(List<byte[]> inputs, List<byte[]> outputs, List<byte[]> kernels) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(Utils.hexToBytes("70736274ff"));
        out.writeBytes(map(
                entry(PSBT.PSBT_GLOBAL_TX_VERSION, "02000000"),
                entry(PSBT.PSBT_GLOBAL_INPUT_COUNT, count(inputs.size())),
                entry(PSBT.PSBT_GLOBAL_OUTPUT_COUNT, count(outputs.size())),
                entry(PSBT.PSBT_GLOBAL_MWEB_KERNEL_COUNT, count(kernels.size())),
                entry(PSBT.PSBT_GLOBAL_VERSION, "02000000")));
        inputs.forEach(out::writeBytes);
        outputs.forEach(out::writeBytes);
        kernels.forEach(out::writeBytes);

        return out.toByteArray();
    }

    private static byte[] mwebInput() {
        return map(
                entry(PSBTInput.PSBT_IN_MWEB_SPENT_OUTPUT_ID, "22".repeat(32)),
                entry(PSBTInput.PSBT_IN_MWEB_SPENT_OUTPUT_PUBKEY, PUBKEY_3),
                entry(PSBTInput.PSBT_IN_MWEB_INPUT_AMOUNT, amount(100_000L)));
    }

    private static byte[] transparentInput() {
        return map(
                entry(PSBTInput.PSBT_IN_WITNESS_UTXO, amount(101_000L) + "160014" + "33".repeat(20)),
                entry(PSBTInput.PSBT_IN_PREVIOUS_TXID, "44".repeat(32)),
                entry(PSBTInput.PSBT_IN_OUTPUT_INDEX, "00000000"));
    }

    private static byte[] transparentOutput(long value) {
        return map(
                entry(PSBTOutput.PSBT_OUT_AMOUNT, amount(value)),
                entry(PSBTOutput.PSBT_OUT_SCRIPT, "0014" + "55".repeat(20)));
    }

    private static byte[] unsignedOutput(long value, String address) {
        return map(
                entry(PSBTOutput.PSBT_OUT_AMOUNT, amount(value)),
                entry(PSBTOutput.PSBT_OUT_MWEB_STEALTH_ADDRESS, address));
    }

    //The amount is whatever the PSBT says: the value that was signed is hidden in the commitment
    private static byte[] signedOutput(long claimedValue, String claimedAddress) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_AMOUNT, amount(claimedValue)));
        if(claimedAddress != null) {
            out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_STEALTH_ADDRESS, claimedAddress));
        }
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_OUTPUT_COMMIT, COMMIT));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_FEATURES, "01"));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_SENDER_PUBKEY, PUBKEY_1));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_OUTPUT_PUBKEY, PUBKEY_2));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_STANDARD_FIELDS, PUBKEY_3 + "07" + "66".repeat(8) + "77".repeat(16)));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_RANGE_PROOF, "88".repeat(40)));
        out.writeBytes(entry(PSBTOutput.PSBT_OUT_MWEB_SIGNATURE, SIGNATURE));
        out.write(0);

        return out.toByteArray();
    }

    private static byte[] unsignedKernel() {
        return map(entry(PSBTKernel.PSBT_KERNEL_MWEB_FEE, amount(1_000L)));
    }

    private static byte[] signedKernel() {
        return map(
                entry(PSBTKernel.PSBT_KERNEL_MWEB_EXCESS_COMMIT, COMMIT),
                entry(PSBTKernel.PSBT_KERNEL_MWEB_STEALTH_EXCESS, PUBKEY_1),
                entry(PSBTKernel.PSBT_KERNEL_MWEB_FEE, amount(1_000L)),
                entry(PSBTKernel.PSBT_KERNEL_MWEB_FEATURES, "01"),
                entry(PSBTKernel.PSBT_KERNEL_MWEB_SIGNATURE, SIGNATURE));
    }

    private static byte[] map(byte[]... entries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for(byte[] entry : entries) {
            out.writeBytes(entry);
        }
        out.write(0);

        return out.toByteArray();
    }

    //Every key here is one byte and every value is shorter than 253 bytes, so each length is a single byte
    private static byte[] entry(byte type, String valueHex) {
        byte[] value = Utils.hexToBytes(valueHex);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(1);
        out.write(type);
        out.write(value.length);
        out.writeBytes(value);

        return out.toByteArray();
    }

    private static String count(int count) {
        return Utils.bytesToHex(new byte[] {(byte)count});
    }

    private static String amount(long value) {
        byte[] bytes = new byte[8];
        Utils.int64ToByteArrayLE(value, bytes, 0);
        return Utils.bytesToHex(bytes);
    }
}
