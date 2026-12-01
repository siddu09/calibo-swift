# CreateNewUserStoryWithMandatoryFields

Target: `tests.ui.PRO.DefineTest.CreateNewUserStoryWithMandatoryFields`. Inspect existing coverage before implementing; this method is already present in the inspected checkout.

## Prerequisites

- Reuse the implementation behind ProductTest.createPrivateProductWithMandatoryFields to create a fresh private product with mandatory fields in an existing portfolio. UAT portfolio: `portfolio_1747`; QA portfolio: `AutomationPortfolio_20260921_1747`. Store these in the corresponding Define JSON files.
- On Additional Details → Others, enter a meaningful unique product code. Select Agile Tool Project Key `CDA`, Wikispace `Playground`, Root Page `/wiki/spaces/PLAYG/pages/3002990659/Known+Issues`, Policy Template `PRO-Automation-Policy_Template`, and Tags `Digital`.
- Save and verify `Product details saved successfully` using the expected message from JSON.
- Use a separate feature preparation helper: look up the configured feature in the active environment and appropriate product scope; reuse it when present. If absent, create it with mandatory fields, persist its name to the active environment's Define JSON, reload/use that name in the same run and continue through Go to Product. Maintain feature keys in both QA and UAT files without copying resource identities between environments.
- Reconcile fresh-product creation with reusable feature ownership against actual application behavior. If a feature belongs to another product and cannot be reused under the new one, ask for the intended lifecycle before implementing contradictory setup or cleanup.
- Open the selected feature and click Define.

## Story creation

1. Under User Stories, click +New and select Story.
2. Handle the external Jira login/window when presented: choose Microsoft and use the existing configured `user.PRO` and `pass.PRO` from QA properties for the QA run. Use existing credential loading; never hardcode or log credentials.
3. Click Create, enter a meaningful Summary and description/type according to the actual form.
4. Follow the requested Create action to the Components step; inspect the form to distinguish transitions from final submission and avoid duplicate issues.
5. Scroll as needed, search Components for PRO and select PRO; click the final Create action.
6. Assert the Created Story notification and capture its changing unique issue number using the existing parsing/validation conventions. Store expected fixed text in both Define JSON files; assert the ID pattern and nonempty captured ID rather than hardcoding a number.
7. Switch back to the original Calibo window after verification. Verify the resulting story where supported by the existing flow.
8. Store the created story ID and other execution data in the existing Excel output using ProExecutionData and ProExecutionResultWriter. Generate fresh scenario data for every execution.

When execution is requested, run this method alone in QA in headed/UI mode and verify its result. Follow existing cleanup conventions only where compatible with feature reuse; do not delete a deliberately reusable feature without resolving that lifecycle conflict. Stop and ask a focused question if credentials, access, DOM evidence or lifecycle requirements block progress; avoid repeated speculative runs.
