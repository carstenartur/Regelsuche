"""Post-evaluation check of frozen A011795 forecasts against its published definition."""
import argparse
import json
import math
import subprocess


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java")
    parser.add_argument("--classpath", required=True)
    args = parser.parse_args()
    reference = [math.comb(n, 4) // 5 for n in range(1001)]
    execution = subprocess.run([args.java, "-Xmx256m", "-cp", args.classpath, "SequenceWorker", "polynomial", "976"],
                               input=",".join(map(str, reference[:25])) + "\n", text=True, capture_output=True,
                               check=True, timeout=30)
    lines = execution.stdout.splitlines()
    if len(lines) != 2 or lines[0] != "ready":
        raise ValueError("unexpected worker response")
    predicted = [] if lines[1] == "-" else [int(value) for value in lines[1].split(",")]
    result = {"identifier": "A011795", "reference": "floor(binomial(n,4)/5)", "input_terms": 25,
              "last_index": 1000, "expected": 976, "returned": len(predicted), "exact": predicted == reference[25:]}
    print(json.dumps(result, indent=2))
