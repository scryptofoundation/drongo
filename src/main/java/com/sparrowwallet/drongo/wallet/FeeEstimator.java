package com.sparrowwallet.drongo.wallet;

import java.util.List;
import java.util.Map;

public interface FeeEstimator {
    /**
     * The fee a transaction spending the given utxos to the given outputs must pay.
     *
     * @param standardFee the fee the wallet worked out from the transaction's size and the fee rate (or the fee the user set), which is
     *                    the answer for any transaction this estimator has nothing to add to
     */
    long calcFee(Wallet wallet, Map<BlockTransactionHashIndex, WalletNode> utxos,
                 List<WalletTransaction.Output> outputs, double feeRate, long standardFee);
}
