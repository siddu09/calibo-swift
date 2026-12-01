# CreateNewFeatureWithMandatoryFields

## Category and data

Target `tests.ui.PRO.FeatureTest.CreateNewFeatureWithMandatoryFields`. The request also mentions success in DefineTest; use the explicitly named new Feature category and FeatureTest, and explain that interpretation. Recheck whether the class/method already exists before creating it.

Keep all new scenario inputs, validation messages and expected messages in `src/test/resources/testdata/files/Pro/feature.json` (QA) and `feature_UAT.json` (UAT). Reuse the existing QA file and add the UAT file only if missing; preserve unrelated scenarios. Mirror schema changes in both environments; runtime values must remain scoped to the active environment. Use the existing data and loader patterns without modifying existing method behavior.

Portfolio: QA `AutomationPortfolio_20260921_1747`; UAT `portfolio_1747`. Create a new private product and feature for each execution using the existing unique-data generation. Do not inherit unrelated Define Others-tab/Jira setup steps.

## Reuse map and acceptance sequence

1. Inspect `ProductFlows.deleteProductWhenFeatureIsLinkedToProduct`: it already creates a private product, opens its Features tab, calls `FeatureFlows.createFeatureWithMandatoryFields(FeatureData)`, views feature details, records execution data, deletes the feature, validates unlinking, opens the product and deletes it. Reuse its constituent helpers for a new Feature-category flow, without changing the existing method or calling a TestNG test as a helper. Avoid blindly invoking the whole flow: it controls product data and deletes resources before a Feature test can make its own assertions.
2. Create the private product with mandatory fields using existing ProductFlows helpers and the active environment's configured portfolio. Preserve necessary Product dependencies; remove only unused references.
3. Create the feature with mandatory fields through the existing FeatureFlows/FeatureBuildingBlock implementation. Keep genuinely new orchestration in a separate FeatureFlows method and new actions in FeatureBuildingBlock; locators stay in the corresponding pages.
4. Verify feature creation and mandatory details using existing FeatureValidation and expected values from Feature JSON. Record the actual created feature name and available identifier in execution data and Excel before deletion.
5. Reuse the deletion behavior of `DefineFlows.deleteDefineProductAndFeature`: it opens the recorded product, opens the recorded feature, calls FeatureBuildingBlock.deleteFeature, validates its notification and unlinking, then calls ProductFlows.deleteProduct. Call existing compatible helpers through a new Feature cleanup entry point; do not alter that Define method or copy its entire body when existing helpers suffice. Ensure the final cleanup calls the existing product delete function.
6. Delete the created feature first, verify deletion, then delete the created product and verify deletion. Scope cleanup to resources from this execution; preserve the existing portfolio. Keep original failure evidence if cleanup also fails.
7. Persist execution results through ProExecutionData and ProExecutionResultWriter, following existing workbook/sheet conventions. The request's “Created story id” is inherited wording: this feature-only case creates no story. Record feature identifiers in appropriate existing fields; do not fabricate a story ID or silently overload its field. If the workbook lacks a Feature mapping, add a separate mapping consistent with current writer contracts or ask which column is intended.

## Validation and execution

Compile/test-compile and validate both JSON files. For an implementation request including execution, run this target alone in QA with a visible browser, confirm assertions and cleanup, then run it in UAT with a visible browser only if QA passed. Use fresh resources in UAT. Preserve runner listeners and verify active environment from nonsecret evidence. Report results separately and provide the Excel/report paths. If QA fails, do not run UAT. Follow bounded retries from the creation skill and ask focused questions for blockers rather than looping.

## Future Feature cases

This is one reference scenario. Future requests supply their own test name, ordered steps, prerequisites, assertions and cleanup needs. Reuse the same category structure and shared context; do not force future tests to create/delete a product or use this method name unless requested.

## Required test method signature and order

Follow DefineTest's annotation order, public void signature, logging and thin sequential calls. For this implemented scenario, use:

```java
@Step("Create a new feature with mandatory fields")
@Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
public void CreateNewFeatureWithMandatoryFields() {
    LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting CreateNewFeatureWithMandatoryFields");
    FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE);
    featureFlows.createNewFeatureWithMandatoryFields(data);
    ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE, executionData);
    featureFlows.deleteFeatureScenarioResources(data);
    LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed CreateNewFeatureWithMandatoryFields");
}
```

The cleanup flow must delete and validate the feature first, then delete and validate the product. Persist the generated names, IDs and other execution data before calling cleanup. Keep this test body free of per-case try/catch/finally logic. This straight-line style intentionally stops after a failed flow or writer; report remaining resources if that happens. Future cases substitute their own test name, scenario key, flow and step description while preserving this structure and ordering.
