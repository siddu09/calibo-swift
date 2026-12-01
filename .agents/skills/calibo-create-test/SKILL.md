---
name: calibo-create-test
description: Create or extend Calibo Swift PRO UI tests using the shared calibo-context skill, existing flows, resilient page locators and paired QA/UAT data.
---

# Create a Calibo test

Before every invocation, read `../calibo-context/SKILL.md` relative to this skill directory. Follow its source map and conventions, checking the current repository. If it is missing, locate calibo-context under the configured skill root; do not silently proceed without the shared context.

1. Read the user's scenario and build the reuse map required by calibo-context. Check for an existing test and coverage before adding anything. An existing test name must not be duplicated; inspect its gaps and implement only requested missing behavior with new helpers, preserving existing method behavior.
2. Implement the smallest scenario change using the repository's test/flow/building-block/page/validation/data layers. Resolve category, class, method name, prerequisites, ordered steps, assertions, data files, output identifiers, cleanup and requested execution environments from the current request. Keep environment data additions in both category JSON files. Scenario references are examples for their named case, not fixed names or steps for future cases. Match existing TestNG groups, Allure steps, logging and result persistence.
3. Validate JSON parsing and compile/test-compile as appropriate. When the user requests execution, run only the target method with a visible browser using verified runner settings and the requested environment order. For the Feature reference scenario, run QA first and UAT only after QA passes; each run creates fresh data and uses its own environment configuration. Preserve suite listeners and environment setup; use a temporary focused suite if necessary rather than changing the committed suite to run one test. Do not run the entire UI suite to check a single scenario.
4. Verify observable outcomes, capture the generated entity ID appropriate to the scenario and write the normal Excel result. Report the precise run result and artifact locations. Never claim success from compilation alone. Inspect failure evidence before retrying; allow at most one rerun after an evidence-based fix for the same blocker, then ask for missing information. Do not repeatedly create products or stories while debugging.

## User story reference scenario

Read `references/create-user-story.md` when implementing or reviewing `DefineTest.CreateNewUserStoryWithMandatoryFields`. It records the user's requested acceptance steps, not proof of current implementation or authorization to run it on every skill invocation. Other tests use their own supplied steps and the same shared conventions.

## Feature reference scenario

Read `references/create-feature.md` for `FeatureTest.CreateNewFeatureWithMandatoryFields`. On a request to design/update skills, save the scenario and update guidance only. On a request to implement/run a test, perform that work using the guidance. Do not turn a stored execution example into standing authorization to run live tests on every invocation.

## Feature test structure

For Feature tests, follow the shared context's DefineTest-style sequential method pattern. The required success order is scenario flow and assertions → store/verify post-execution Excel data → delete feature → delete product → completion log. Use a single FeatureFlows cleanup call from the test and keep deletion actions and validations in the existing layers. Do not replace this with per-test try/catch/finally boilerplate. Test names, flow methods and scenario keys must match the current case, not a fixed reference name.

For `FeatureTest.CreateNewFeatureWithAllFields`, read `references/create-feature-allfields.md`. Field type and mandatory status are excluded from its milestone/custom-field validations by explicit user instruction.
