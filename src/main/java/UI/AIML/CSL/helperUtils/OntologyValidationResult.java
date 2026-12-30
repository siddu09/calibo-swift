package UI.AIML.CSL.helperUtils;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result model for ontology validation
 * Captures entity and relationship coverage metrics
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OntologyValidationResult {

    // Counts
    private int generatedEntityCount;
    private int referenceEntityCount;
    private int generatedRelationshipCount;
    private int referenceRelationshipCount;

    // Matched counts
    private int matchedEntityCount;
    private int matchedRelationshipCount;

    // Coverage percentages
    private double entityCoveragePercentage;
    private double relationshipCoveragePercentage;

    // Thresholds
    private double entityThreshold = 90.0;
    private double relationshipThreshold = 85.0;

    // Validation status
    private boolean entityCoverageValid;
    private boolean relationshipCoverageValid;
    private boolean overallValid;

    // Domain
    private String domain;
    private String generatedOntologyName;
    private String referenceOntologyName;

    /**
     * Calculate coverage percentages and validate thresholds
     */
    public void calculateAndValidate() {
        // Calculate coverage percentages
        if (referenceEntityCount > 0) {
            entityCoveragePercentage = ((double) matchedEntityCount / referenceEntityCount) * 100;
            entityCoverageValid = entityCoveragePercentage >= entityThreshold;
        } else {
            entityCoveragePercentage = 0;
            entityCoverageValid = false;
        }

        if (referenceRelationshipCount > 0) {
            relationshipCoveragePercentage = ((double) matchedRelationshipCount / referenceRelationshipCount) * 100;
            relationshipCoverageValid = relationshipCoveragePercentage >= relationshipThreshold;
        } else {
            relationshipCoveragePercentage = 0;
            relationshipCoverageValid = false;
        }

        // Overall validation: both must pass
        overallValid = entityCoverageValid && relationshipCoverageValid;
    }

    /**
     * Get human-readable validation summary
     */
    public String getValidationSummary() {
        return String.format(
            "Ontology Validation Summary (%s):\n" +
            "  Generated: %s\n" +
            "  Reference: %s\n" +
            "  Entity Coverage: %.2f%% (threshold: %.0f%%) - %s\n" +
            "  Relationship Coverage: %.2f%% (threshold: %.0f%%) - %s\n" +
            "  Overall: %s",
            domain,
            generatedOntologyName,
            referenceOntologyName,
            entityCoveragePercentage,
            entityThreshold,
            entityCoverageValid ? "✓ PASS" : "✗ FAIL",
            relationshipCoveragePercentage,
            relationshipThreshold,
            relationshipCoverageValid ? "✓ PASS" : "✗ FAIL",
            overallValid ? "✓ VALID" : "✗ INVALID"
        );
    }
}
