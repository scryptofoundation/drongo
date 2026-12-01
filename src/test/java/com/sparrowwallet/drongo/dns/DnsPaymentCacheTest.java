package com.sparrowwallet.drongo.dns;

import com.sparrowwallet.drongo.address.Address;
import com.sparrowwallet.drongo.silentpayments.SilentPayment;
import com.sparrowwallet.drongo.silentpayments.SilentPaymentAddress;
import com.sparrowwallet.drongo.uri.BitcoinURI;
import com.sparrowwallet.drongo.wallet.Payment;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class DnsPaymentCacheTest {
    @Test
    public void paymentLookupMatchesRecipient() throws Exception {
        Address paid = Address.fromString("ltc1qwthe43xeuasklclq4kvhreluv3hu92rzaw0w2q");
        Address other = Address.fromString("ltc1qztwy6xen3zdtt7z0vrgapmjtfz8acjkf9gn9x0");

        DnsPayment otherPayment = new DnsPayment("other@example.com", new BitcoinURI(BitcoinURI.getUriScheme() + ":" + other), new byte[0]);
        DnsPaymentCache.putDnsPayment(paid, otherPayment);
        Assertions.assertNull(DnsPaymentCache.getDnsPayment(new Payment(paid, "label", 1000, false)));

        DnsPayment paidPayment = new DnsPayment("paid@example.com", new BitcoinURI(BitcoinURI.getUriScheme() + ":" + paid), new byte[0]);
        DnsPaymentCache.putDnsPayment(paid, paidPayment);
        Assertions.assertEquals(paidPayment, DnsPaymentCache.getDnsPayment(new Payment(paid, "label", 1000, false)));
    }

    @Test
    public void silentPaymentLookupMatchesRecipient() throws Exception {
        SilentPaymentAddress paid = SilentPaymentAddress.from("ltcsp1qqgste7k9hx0qftg6qmwlkqtwuy6cycyavzmzj85c6qdfhjdpdjtdgqjuexzk6murw56suy3e0rd2cgqvycxttddwsvgxe2usfpxumr70xcm2vdcy");
        SilentPaymentAddress other = SilentPaymentAddress.from("ltcsp1qqgrz6j0lcqnc04vxccydl0kpsj4frfje0ktmgcl2t346hkw30226xqupawdf48k8882j0strrvcmgg2kdawz53a54dd376ngdhak364hzc90fdam");

        DnsPayment otherPayment = new DnsPayment("other@example.com", new BitcoinURI(BitcoinURI.getUriScheme() + ":?" + BitcoinURI.getSilentPaymentsAddressField() + "=" + other.getAddress()), new byte[0]);
        DnsPaymentCache.putDnsPayment(paid, otherPayment);
        Assertions.assertNull(DnsPaymentCache.getDnsPayment(new SilentPayment(paid, "label", 1000, false)));

        DnsPayment paidPayment = new DnsPayment("paid@example.com", new BitcoinURI(BitcoinURI.getUriScheme() + ":?" + BitcoinURI.getSilentPaymentsAddressField() + "=" + paid.getAddress()), new byte[0]);
        DnsPaymentCache.putDnsPayment(paid, paidPayment);
        Assertions.assertEquals(paidPayment, DnsPaymentCache.getDnsPayment(new SilentPayment(paid, "label", 1000, false)));
    }
}
