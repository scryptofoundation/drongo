package com.sparrowwallet.drongo.wallet;

import com.sparrowwallet.drongo.ExtendedKey;
import com.sparrowwallet.drongo.KeyDerivation;
import com.sparrowwallet.drongo.psbt.PSBT;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The MWEB daemon hands back each account key of a PSBT with the four bytes of its master fingerprint in the opposite order. The pair below
 * is what the app sent to psbtSign for a 2 of 3 Litecoin wallet of throwaway test keys and what the daemon answered, with nothing MWEB in it.
 */
public class MwebDaemonAnswerTest {
    @Test
    public void theDaemonsAnswerCarriesTheFingerprintsReversed() throws Exception {
        PSBT answer = PSBT.fromString(ANSWER);

        //This is the fault of the daemon that the app must not pass on. If a later daemon stops doing it, this fixture no longer stands for it
        Assertions.assertEquals(List.of("c40d0c55", "15a707c8", "781f6676"), fingerprints(answer));
    }

    @Test
    public void theAccountKeysOfThePsbtSentAreKeptInTheAnswer() throws Exception {
        PSBT sent = PSBT.fromString(SENT);
        PSBT answer = PSBT.fromString(ANSWER);

        MwebUtils.psbtKeepAccountKeys(sent, answer);

        Assertions.assertEquals(List.of("550c0dc4", "c807a715", "76661f78"), fingerprints(answer));
        Assertions.assertEquals(SENT, answer.toBase64String(), "With its account keys put back the answer is the PSBT that was sent");
    }

    @Test
    public void anAnswerCombinedIntoThePsbtSentLeavesItsFingerprintsAlone() throws Exception {
        PSBT sent = PSBT.fromString(SENT);
        PSBT answer = PSBT.fromString(ANSWER);

        MwebUtils.psbtKeepAccountKeys(sent, answer);
        sent.combine(answer);

        Assertions.assertEquals(List.of("550c0dc4", "c807a715", "76661f78"), fingerprints(sent));
    }

    @Test
    public void aPsbtSentWithoutAccountKeysGainsNone() throws Exception {
        PSBT sent = PSBT.fromString(SENT);
        sent.getExtendedPublicKeys().clear();
        PSBT answer = PSBT.fromString(ANSWER);

        MwebUtils.psbtKeepAccountKeys(sent, answer);

        Assertions.assertTrue(answer.getExtendedPublicKeys().isEmpty());
    }

    private static List<String> fingerprints(PSBT psbt) {
        List<String> fingerprints = new ArrayList<>();
        for(Map.Entry<ExtendedKey, KeyDerivation> entry : psbt.getExtendedPublicKeys().entrySet()) {
            fingerprints.add(entry.getValue().getMasterFingerprint());
        }
        return fingerprints;
    }

    private static final String SENT = "cHNidP8BAH0BAAAAARh2qxX21Q0c5OBsooMH4CTgHnC6Z8Kx9CzshCW22zcyAAAAAAD/////AgAtMQEAAAAAFgAUAu6UfTkP0q+tJu2dA8jMCEnPAJzgPMgBAAAAACIAIIh7UtbEA/NYROwKGtS1ggFTqM1oQe+/F0YNJzcDWYKjAAAAAE8BBIiyHgQhk2PZgAAAAjWYM2tOIo7AVHL4egfTTlgKUxeZwhTP4ffxZoquZHCtAyFjs+x+y4r5AwPzejaUaxeaAkZr3nPlHvdNE2MBUHApFFUMDcQwAACAAgAAgAAAAIACAACATwEEiLIeBFvU/gWAAAACvxKrqtdsJzOMNlsl8lZtTDvKWoiLHjEa1HOpMUK8kiQCNj8qI8/I8V+C7IkgTgmQ7CuV2m3PADxsU9TgthKLMsgUyAenFTAAAIACAACAAAAAgAIAAIBPAQSIsh4EtZjL6IAAAALiWWSbRwYp5KGDQFd8CnhxLvwYx5LADLtaB0KhmfzwRwNFAKmk2HWXoA31WfMYeOwfy5C+uctl8+m8mVYbgbp9mxR2Zh94MAAAgAIAAIAAAACAAgAAgAABAF4BAAAAAZG9GWc3za5UgTtnfm1MpczzXE6oaXuLLFjwZ/QwsFC8AQAAAAD/////AYDw+gIAAAAAIgAgjEPz9wrS52tK63C3pZpxc3I0bqMG2rbk/e4RbqmupxYAAAAAAQErgPD6AgAAAAAiACCMQ/P3CtLna0rrcLelmnFzcjRuowbatuT97hFuqa6nFgEFaVIhApixNznw8yS44X8/0FYfrg9HgsNZ9nY2QFMZY5lOW2rwIQLQ/e4b6o0jkH2SJHdAE0FVOkzFR/grPvPnG0eavcgB/SEDE/OkqTcWvZld+fmsm4UcXsHDCsAzE4UIC1vkO9ludsZTriIGApixNznw8yS44X8/0FYfrg9HgsNZ9nY2QFMZY5lOW2rwHMgHpxUwAACAAgAAgAAAAIACAACAAAAAAAAAAAAiBgLQ/e4b6o0jkH2SJHdAE0FVOkzFR/grPvPnG0eavcgB/RxVDA3EMAAAgAIAAIAAAACAAgAAgAAAAAAAAAAAIgYDE/OkqTcWvZld+fmsm4UcXsHDCsAzE4UIC1vkO9ludsYcdmYfeDAAAIACAACAAAAAgAIAAIAAAAAAAAAAAAAAAQFpUiECqSArTB+MoQ4dYSSMzfPtsTDkq5dyz7h2VtUHaAcr+tEhAsYiRLgNossDQDY9IElO02cHu5m/Y9TTRNQKVCd4LRS4IQM/LR/VTMdF36m+aX5n/w2FQOW6eLb0KHsm/ir4Kkh7QFOuIgICqSArTB+MoQ4dYSSMzfPtsTDkq5dyz7h2VtUHaAcr+tEcVQwNxDAAAIACAACAAAAAgAIAAIABAAAAAAAAACICAsYiRLgNossDQDY9IElO02cHu5m/Y9TTRNQKVCd4LRS4HHZmH3gwAACAAgAAgAAAAIACAACAAQAAAAAAAAAiAgM/LR/VTMdF36m+aX5n/w2FQOW6eLb0KHsm/ir4Kkh7QBzIB6cVMAAAgAIAAIAAAACAAgAAgAEAAAAAAAAAAA==";

    private static final String ANSWER = "cHNidP8BAH0BAAAAARh2qxX21Q0c5OBsooMH4CTgHnC6Z8Kx9CzshCW22zcyAAAAAAD/////AgAtMQEAAAAAFgAUAu6UfTkP0q+tJu2dA8jMCEnPAJzgPMgBAAAAACIAIIh7UtbEA/NYROwKGtS1ggFTqM1oQe+/F0YNJzcDWYKjAAAAAE8BBIiyHgQhk2PZgAAAAjWYM2tOIo7AVHL4egfTTlgKUxeZwhTP4ffxZoquZHCtAyFjs+x+y4r5AwPzejaUaxeaAkZr3nPlHvdNE2MBUHApFMQNDFUwAACAAgAAgAAAAIACAACATwEEiLIeBFvU/gWAAAACvxKrqtdsJzOMNlsl8lZtTDvKWoiLHjEa1HOpMUK8kiQCNj8qI8/I8V+C7IkgTgmQ7CuV2m3PADxsU9TgthKLMsgUFacHyDAAAIACAACAAAAAgAIAAIBPAQSIsh4EtZjL6IAAAALiWWSbRwYp5KGDQFd8CnhxLvwYx5LADLtaB0KhmfzwRwNFAKmk2HWXoA31WfMYeOwfy5C+uctl8+m8mVYbgbp9mxR4H2Z2MAAAgAIAAIAAAACAAgAAgAABAF4BAAAAAZG9GWc3za5UgTtnfm1MpczzXE6oaXuLLFjwZ/QwsFC8AQAAAAD/////AYDw+gIAAAAAIgAgjEPz9wrS52tK63C3pZpxc3I0bqMG2rbk/e4RbqmupxYAAAAAAQErgPD6AgAAAAAiACCMQ/P3CtLna0rrcLelmnFzcjRuowbatuT97hFuqa6nFgEFaVIhApixNznw8yS44X8/0FYfrg9HgsNZ9nY2QFMZY5lOW2rwIQLQ/e4b6o0jkH2SJHdAE0FVOkzFR/grPvPnG0eavcgB/SEDE/OkqTcWvZld+fmsm4UcXsHDCsAzE4UIC1vkO9ludsZTriIGApixNznw8yS44X8/0FYfrg9HgsNZ9nY2QFMZY5lOW2rwHMgHpxUwAACAAgAAgAAAAIACAACAAAAAAAAAAAAiBgLQ/e4b6o0jkH2SJHdAE0FVOkzFR/grPvPnG0eavcgB/RxVDA3EMAAAgAIAAIAAAACAAgAAgAAAAAAAAAAAIgYDE/OkqTcWvZld+fmsm4UcXsHDCsAzE4UIC1vkO9ludsYcdmYfeDAAAIACAACAAAAAgAIAAIAAAAAAAAAAAAAAAQFpUiECqSArTB+MoQ4dYSSMzfPtsTDkq5dyz7h2VtUHaAcr+tEhAsYiRLgNossDQDY9IElO02cHu5m/Y9TTRNQKVCd4LRS4IQM/LR/VTMdF36m+aX5n/w2FQOW6eLb0KHsm/ir4Kkh7QFOuIgICqSArTB+MoQ4dYSSMzfPtsTDkq5dyz7h2VtUHaAcr+tEcVQwNxDAAAIACAACAAAAAgAIAAIABAAAAAAAAACICAsYiRLgNossDQDY9IElO02cHu5m/Y9TTRNQKVCd4LRS4HHZmH3gwAACAAgAAgAAAAIACAACAAQAAAAAAAAAiAgM/LR/VTMdF36m+aX5n/w2FQOW6eLb0KHsm/ir4Kkh7QBzIB6cVMAAAgAIAAIAAAACAAgAAgAEAAAAAAAAAAA==";
}
