package com.sparrowwallet.drongo.dns;

import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.uri.BitcoinURI;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.util.Optional;

public class DnsPaymentTest {
    //Upstream's sp1 and tsp1 vectors, written with Litecoin's HRPs (the same keys)
    private static final String MAINNET_SP_ADDRESS = "ltcsp1qqt6yk6yp7xnk5jwkjmxkyctm3udxc93l0crpdvtfmz5s2tawy4rq5q37gnh5489gj6zmzsdjealvnhnyhx7tg28nzajvh9ffl76whpp3n5jjn6cn";
    private static final String TESTNET_SP_ADDRESS = "tltcsp1qqwxt00syn5rauhpv82cn4uq5n88yu5j6gwe6mwl9cv5050kpts9mzqhpvc7n636495v0je9acqya8gntg64wt9rla87mqleg6e8e7n2nas3a40m8";

    @Test
    public void validNames() {
        Assertions.assertEquals(Optional.of("craig@sparrowwallet.com"), DnsPayment.getHrn("craig@sparrowwallet.com"));
        Assertions.assertEquals(Optional.of("craig@sparrowwallet.com"), DnsPayment.getHrn("₿craig@sparrowwallet.com"));
        Assertions.assertTrue(DnsPayment.getHrn("first.last_1-x@pay.example.co").isPresent());
    }

    @Test
    public void invalidNames() {
        Assertions.assertTrue(DnsPayment.getHrn("bitcoin:bc1qwthe43xeuasklclq4kvhreluv3hu92rzej42js?x=y@pay.example.com").isEmpty());
        Assertions.assertTrue(DnsPayment.getHrn("craig@sparrowwallet.com.").isEmpty());
        Assertions.assertTrue(DnsPayment.getHrn("cr aig@sparrowwallet.com").isEmpty());
        Assertions.assertTrue(DnsPayment.getHrn("craig@sparrowwallet").isEmpty());
        Assertions.assertTrue(DnsPayment.getHrn("a@b@sparrowwallet.com").isEmpty());
        Assertions.assertThrows(IllegalArgumentException.class, () -> new DnsPaymentResolver("bitcoin:bc1qwthe43xeuasklclq4kvhreluv3hu92rzej42js?x=y@pay.example.com"));
    }

    @Test
    public void otherNetworkSilentPaymentAddress() throws Exception {
        //Litecoin's ltcsp (mainnet) and tltcsp (testnet); a coin without silent payments is skipped
        String hrp = BitcoinURI.getSilentPaymentsAddressField();
        Assumptions.assumeTrue("ltcsp".equals(hrp) || "tltcsp".equals(hrp));
        String otherHrp = hrp.equals("ltcsp") ? "tltcsp" : "ltcsp";
        String address = hrp.equals("ltcsp") ? MAINNET_SP_ADDRESS : TESTNET_SP_ADDRESS;
        String otherAddress = hrp.equals("ltcsp") ? TESTNET_SP_ADDRESS : MAINNET_SP_ADDRESS;

        DnsPayment otherNetwork = getDnsPayment(BitcoinURI.getUriScheme() + ":?" + otherHrp + "=" + otherAddress);
        Assertions.assertTrue(otherNetwork.hasOtherNetworkSilentPaymentAddress());
        Assertions.assertFalse(otherNetwork.hasMisplacedSilentPaymentAddress());

        DnsPayment misplaced = getDnsPayment(BitcoinURI.getUriScheme() + ":?" + otherHrp + "=" + address);
        Assertions.assertFalse(misplaced.hasOtherNetworkSilentPaymentAddress());
        Assertions.assertTrue(misplaced.hasMisplacedSilentPaymentAddress());

        DnsPayment current = getDnsPayment(BitcoinURI.getUriScheme() + ":?" + hrp + "=" + address);
        Assertions.assertTrue(current.hasSilentPaymentAddress());
        Assertions.assertFalse(current.hasOtherNetworkSilentPaymentAddress());
        Assertions.assertFalse(current.hasMisplacedSilentPaymentAddress());

        DnsPayment none = getDnsPayment(BitcoinURI.getUriScheme() + ":?label=x");
        Assertions.assertFalse(none.hasOtherNetworkSilentPaymentAddress());
        Assertions.assertFalse(none.hasMisplacedSilentPaymentAddress());
    }

    private static DnsPayment getDnsPayment(String uri) throws Exception {
        return new DnsPayment("craig@sparrowwallet.com", new BitcoinURI(uri), new byte[0]);
    }
}
