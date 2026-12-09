"""Independent SVD refit and free simulation of the two frozen Java-selected shapes."""
import argparse
import csv
import math
from pathlib import Path

import numpy as np
from scipy.io import loadmat


def refit(u, y, na, nb, degree, implicit):
    lag = max(na, nb)
    response = y[lag:]
    columns = [np.ones(response.shape)]
    columns.extend(u[lag-j:len(u)-j] for j in range(nb+1))
    for j in range(1, na+1):
        columns.extend(y[lag-j:len(y)-j]**d for d in range(1, degree+1))
    if implicit:
        columns.append(-(response**3))
    design = np.column_stack(columns)
    # Normalize without centering. Use LAPACK SVD, independent of the Java QR.
    scale = np.linalg.norm(design, axis=0)
    coeff, _, rank, _ = np.linalg.lstsq(design/scale, response, rcond=None)
    if rank != len(scale):
        raise ValueError("rank-deficient independently selected design")
    return coeff/scale


def free_simulation(coeff, shape, u, initial_y):
    na, nb, degree, implicit = shape
    pred = list(initial_y)
    for i in range(len(initial_y), len(u)):
        value = coeff[0]+sum(coeff[j+1]*u[i-j] for j in range(nb+1))
        k = nb+2
        for lag in range(1, na+1):
            for power in range(1, degree+1):
                value += coeff[k]*pred[i-lag]**power
                k += 1
        if implicit and coeff[k]>0:
            # Closed-form inverse of x + gamma*x**3 using the triple-angle identity.
            scale = math.sqrt(3*coeff[k])
            value = 2/scale*math.sinh(math.asinh(1.5*scale*value)/3)
        pred.append(value)
    return np.asarray(pred)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("mat", type=Path)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    data = loadmat(args.mat)
    u, y = (data[s].ravel() for s in ("V1", "V2"))
    selection = slice(40650, 105712)
    tests = [("multisine_mV",slice(105712,127400)),("arrow_full_mV",slice(100,40575)),
             ("arrow_no_extrap_mV",slice(100,32100))]
    for row in csv.DictReader(args.report.open(), delimiter="\t"):
        shape = tuple(int(row[key]) for key in ("outputLags","inputLag","degree")) + (row["implicit"] == "true",)
        p = refit(u[selection], y[selection], *shape)
        for key, block in tests:
            measured = y[block]
            predicted = free_simulation(p, shape, u[block], measured[:50])
            rmse = 1000*np.sqrt(np.mean((predicted[50:] - measured[50:])**2))
            print(row["profile"], key, f"{rmse:.12f}")
            if abs(rmse-float(row[key])) > 1e-7:
                raise ValueError(f"independent RMSE disagreement in {key}")
