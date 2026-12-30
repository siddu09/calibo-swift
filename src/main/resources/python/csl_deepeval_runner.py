"""
Scores one semantic-query answer with DeepEval against a local Ollama model.

Usage: python csl_deepeval_runner.py <input.json>

Input JSON is a file, not argv - LLM answers contain newlines and quotes, and
Windows argv quoting mangles them.

    {
      "question": "...",
      "answer": "...",
      "context": "Cypher/SQL the app used to retrieve the answer",
      "model": "llama3:8b",
      "baseUrl": "http://localhost:11434",
      "thresholds": {"faithfulness": 0.90, "relevancy": 0.85, "hallucination": 0.90}
    }

Result JSON goes to stdout. All three metrics run in one process - each one is an
LLM call, and re-loading the model per metric would triple the cost.
"""

import json
import sys
import traceback

from deepeval.metrics import (
    AnswerRelevancyMetric,
    FaithfulnessMetric,
    HallucinationMetric,
)
from deepeval.models import OllamaModel
from deepeval.test_case import LLMTestCase


def score(metric, test_case, name):
    try:
        metric.measure(test_case)
        return {
            "score": round(metric.score, 4) if metric.score is not None else None,
            "passed": bool(metric.success),
            "reason": metric.reason,
            "error": None,
        }
    except Exception as exc:
        return {
            "score": None,
            "passed": False,
            "reason": None,
            "error": f"{type(exc).__name__}: {exc}",
        }


def main():
    if len(sys.argv) < 2:
        print(json.dumps({"error": "usage: csl_deepeval_runner.py <input.json>"}))
        return 2

    with open(sys.argv[1], "r", encoding="utf-8") as fh:
        cfg = json.load(fh)

    question = cfg["question"]
    answer = cfg["answer"]
    context = cfg.get("context") or ""
    thresholds = cfg.get("thresholds", {})

    model = OllamaModel(
        model=cfg.get("model", "llama3:8b"),
        base_url=cfg.get("baseUrl", "http://localhost:11434"),
        temperature=0,
    )

    # context feeds HallucinationMetric, retrieval_context feeds FaithfulnessMetric.
    # Both get the retrieval evidence - it is the only ground truth we have.
    test_case = LLMTestCase(
        input=question,
        actual_output=answer,
        context=[context] if context else [""],
        retrieval_context=[context] if context else [""],
    )

    # async_mode off so failures surface as plain exceptions per metric
    results = {
        "relevancy": score(
            AnswerRelevancyMetric(
                threshold=thresholds.get("relevancy", 0.85),
                model=model, async_mode=False),
            test_case, "relevancy"),
        "faithfulness": score(
            FaithfulnessMetric(
                threshold=thresholds.get("faithfulness", 0.90),
                model=model, async_mode=False),
            test_case, "faithfulness"),
        "hallucination": score(
            HallucinationMetric(
                # DeepEval 4.x: higher is better, passes when score >= threshold
                threshold=thresholds.get("hallucination", 0.90),
                model=model, async_mode=False),
            test_case, "hallucination"),
    }

    results["allPassed"] = all(r["passed"] for r in results.values() if isinstance(r, dict))
    results["model"] = cfg.get("model", "llama3:8b")
    print(json.dumps(results))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception:
        print(json.dumps({"error": traceback.format_exc()}))
        sys.exit(1)
