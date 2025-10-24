
package com.example.election;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

public class ElectionSystemTest {

    @Test
    public void smokeTestParsesAndRuns() throws Exception {
        Path path = Path.of("sample_voting.dat");
        ElectionSystem.ParsedInput parsed = ElectionSystem.parseVotingDat(path);
        ElectionSystem.ValidationResult validated = ElectionSystem.validateBallots(parsed.regions, parsed.ballots);
        ElectionSystem.Scores scores = ElectionSystem.scoreBallots(validated.validBallots);
        var chief = ElectionSystem.pickChiefOfficer(scores.overall);
        assertNotNull(chief);
        assertTrue(chief.getValue() >= 0);
    }
}
