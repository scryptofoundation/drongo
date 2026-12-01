package com.sparrowwallet.drongo.dns;

import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.silentpayments.SilentPaymentAddress;
import com.sparrowwallet.drongo.uri.BitcoinURI;
import org.xbill.DNS.*;
import org.xbill.DNS.Record;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.sparrowwallet.drongo.dns.RecordUtils.fromWire;

public record DnsPayment(String hrn, BitcoinURI bitcoinURI, byte[] proofChain) {
    public static final Pattern HRN_PATTERN = Pattern.compile("[A-Za-z0-9_+-]+(?:\\.[A-Za-z0-9_+-]+)*@[A-Za-z0-9_-]+(?:\\.[A-Za-z0-9_-]+)*\\.[A-Za-z0-9_-]{2,}");

    public String toString() {
        return "₿" + hrn;
    }

    public long getTTL() {
        long ttl = DnsPaymentCache.MAX_TTL_SECONDS;
        DNSInput in = new DNSInput(proofChain);
        while(in.remaining() > 0) {
            try {
                Record record = fromWire(in, Section.ANSWER, false);
                ttl = Math.min(ttl, record.getTTL());
            } catch(WireParseException e) {
                //ignore
            }
        }

        return ttl;
    }

    public boolean hasAddress() {
        return bitcoinURI.getAddress() != null;
    }

    public boolean hasSilentPaymentAddress() {
        return bitcoinURI.getSilentPaymentAddress() != null;
    }

    public boolean hasOtherNetworkSilentPaymentAddress() {
        return getOtherNetworkSilentPaymentValues().anyMatch(value -> !isSilentPaymentAddress(value));
    }

    public boolean hasMisplacedSilentPaymentAddress() {
        return getOtherNetworkSilentPaymentValues().anyMatch(DnsPayment::isSilentPaymentAddress);
    }

    private Stream<Object> getOtherNetworkSilentPaymentValues() {
        //Each network takes its silent payment HRP from the active coin, which may lack the network or the feature (null, or a refusal)
        String activeHrp = BitcoinURI.getSilentPaymentsAddressField();
        return Arrays.stream(Network.values()).map(DnsPayment::silentPaymentsAddressHrp).filter(Objects::nonNull).distinct()
                .filter(hrp -> !hrp.equals(activeHrp)).map(bitcoinURI::getParameterByName).filter(Objects::nonNull);
    }

    private static String silentPaymentsAddressHrp(Network network) {
        try {
            return network.getSilentPaymentsAddressHrp();
        } catch(RuntimeException e) {
            return null;
        }
    }

    private static boolean isSilentPaymentAddress(Object value) {
        try {
            SilentPaymentAddress.from(value.toString());
            return true;
        } catch(Exception e) {
            return false;
        }
    }

    public static Optional<String> getHrn(String value) {
        String hrn = value.startsWith("₿") ? value.substring(1) : value;
        return HRN_PATTERN.matcher(hrn).matches() ? Optional.of(hrn) : Optional.empty();
    }
}
