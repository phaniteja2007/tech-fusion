from pathlib import Path
import csv

INPUT = Path("data/input.txt")
OUTPUT = Path("data/yield_result.txt")
DATASET = Path("python/yield_dataset.csv")

def load_input():
    values = {}
    if INPUT.exists():
        for line in INPUT.read_text().splitlines():
            if "=" in line:
                k, v = line.split("=", 1)
                try:
                    values[k.strip()] = float(v.strip())
                except ValueError:
                    values[k.strip()] = v.strip()
    return values

def load_rows(crop):
    rows = []
    if not DATASET.exists():
        return rows
    with DATASET.open(newline="") as f:
        for r in csv.DictReader(f):
            if r["crop"].lower() == crop.lower():
                rows.append([
                    1.0,
                    float(r["rainfall"]),
                    float(r["soil_moisture"]),
                    float(r["temperature"]),
                    float(r["humidity"])
                ] + [float(r["yield"])])
    return rows

def transpose(a):
    return [list(x) for x in zip(*a)]

def matmul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(len(b)))
             for j in range(len(b[0]))] for i in range(len(a))]

def inverse(a):
    n = len(a)
    aug = [row[:] + [1.0 if i == j else 0.0 for j in range(n)]
           for i, row in enumerate(a)]

    for col in range(n):
        pivot = max(range(col, n), key=lambda r: abs(aug[r][col]))
        if abs(aug[pivot][col]) < 1e-10:
            return None
        aug[col], aug[pivot] = aug[pivot], aug[col]

        p = aug[col][col]
        aug[col] = [v / p for v in aug[col]]

        for r in range(n):
            if r == col:
                continue
            factor = aug[r][col]
            aug[r] = [aug[r][c] - factor * aug[col][c]
                      for c in range(2*n)]

    return [row[n:] for row in aug]

def regression_predict(rows, features):
    X = [r[:-1] for r in rows]
    y = [[r[-1]] for r in rows]
    Xt = transpose(X)

    # Small ridge term keeps the prototype model numerically stable.
    XtX = matmul(Xt, X)
    for i in range(len(XtX)):
        XtX[i][i] += 0.001

    inv = inverse(XtX)
    if inv is None:
        return None

    beta = matmul(matmul(inv, Xt), y)
    pred = sum(beta[i][0] * features[i] for i in range(len(features)))
    return max(0.0, pred)

values = load_input()
crop = str(values.get("crop", "Rice"))
rows = load_rows(crop)

if len(rows) < 5:
    crop = "Rice"
    rows = load_rows(crop)

features = [
    1.0,
    float(values.get("rainfall", 0)),
    float(values.get("soil_moisture", 0)),
    float(values.get("temperature", 0)),
    float(values.get("humidity", 0))
]

prediction = regression_predict(rows, features)

if prediction is None:
    prediction = 0.0

OUTPUT.write_text(f"{prediction:.2f}")
print(f"Regression yield estimate ({crop}): {prediction:.2f} tons/hectare")
