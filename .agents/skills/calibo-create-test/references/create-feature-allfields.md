# CreateNewFeatureWithAllFields

Target `FeatureTest.CreateNewFeatureWithAllFields`; data key matches the method name in feature.json and feature_UAT.json. Use the existing Feature setup and sequential test signature. Create a fresh private product and feature; choose “Yes, I will add details now”.

Validate displayed values only for milestones and custom fields. The user explicitly excludes field type and mandatory status because these are configuration-only metadata. Do not navigate to configuration or add checks for those properties.

- Overview: High priority.
- Milestones: Workflow Build Window, 30-Nov-2026 - 04-Dec-2026; Operations Team Training, 11-Dec-2026 - 11-Dec-2026; User Acceptance Testing Window, 07-Dec-2026 - 10-Dec-2026; Pilot Rollout Window, 15-Dec-2026 - 18-Dec-2026. Normalize whitespace in configured milestone names for lookup, preserving date assertions.
- Team: select API Automation as owner.
- Custom Fields: verify Automation Reference ONB-AUTO-001; enter the two meaningful onboarding objective lines using Enter; verify rollout options Pilot and General Availability with Pilot default; Target Feature Rollout Date 15-Dec-2026; documentation Customer Onboarding Guide || https://example.com/docs/customer-onboarding; leave Feature Acceptance Criteria blank. Keep exact environment default text in JSON, including intentional whitespace.
- KPIs: create a uniquely named onboarding completion KPI with meaningful description, measurement and target. Select existing Time Horizon, Type and Status options; ignore Reference KPI. Verify the KPI appears. Preserve generated name and selected options in the existing Excel output.
- Others: Customer_Automation, Digital tag and a meaningful value in Million USD; save and validate the successful workstream save response and wizard closure. No exact toast text was supplied; do not invent one.

Use current scenario JSON as the source of expected values. Existing Product page locators are reusable for common additional-detail controls; new Feature-only locators stay in pages.PRO.Features.Feature. Save execution data before feature cleanup followed by product cleanup. Run focused QA headed execution; UAT only after QA passes when execution in both environments is requested.
