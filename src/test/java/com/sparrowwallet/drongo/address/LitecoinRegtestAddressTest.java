package com.sparrowwallet.drongo.address;

import com.sparrowwallet.drongo.Coin;
import com.sparrowwallet.drongo.Network;
import com.sparrowwallet.drongo.Utils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Litecoin Core's regtest writes a script address with version 58 ("Q"), as its testnet does. The address and script
 * below are what Litecoin Core 24.0.1-rc1 returned from validateaddress on regtest.
 */
public class LitecoinRegtestAddressTest {
    @Test
    public void readsAndWritesTheScriptAddressTheNodeReports() throws InvalidAddressException {
        Network previousNetwork = Network.get();
        Coin previousCoin = Coin.beginScope(Coin.LITECOIN);
        Network.set(Network.REGTEST);
        try {
            Address address = Address.fromString("QSpFV7La8cqfa2w8hMnuTBoGMZmFAGySaE");
            Assertions.assertInstanceOf(P2SHAddress.class, address);
            Assertions.assertEquals("a914442294df0e0eaaec6f82f0aa2f3d9ea6d1e0796287", Utils.bytesToHex(address.getOutputScript().getProgram()));
            Assertions.assertEquals("QSpFV7La8cqfa2w8hMnuTBoGMZmFAGySaE", address.toString());
        } finally {
            Network.set(previousNetwork);
            Coin.endScope(previousCoin);
        }
    }
}
