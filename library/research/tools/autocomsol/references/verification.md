# Verification levels and independent checks

Match the check to the claim, and make the check independent of the model that produced the number.

## Choose the level proportional to the claim

Five levels cover everything from an API string to a coupled model; each answers a different question and costs more than the one before it.

| Level            | Question answered                                                     | Cost                        | Artefact                                          |
| ---------------- | --------------------------------------------------------------------- | --------------------------- | ------------------------------------------------- |
| compile          | does the source compile against the real API                          | seconds                     | `<Class>.class`, javac exit code                  |
| API contract     | does the string or key exist, what is its type, default, legal values | one probe process           | `hasProperty`, `properties()`, `getString` output |
| model structure  | did geometry, mesh, and selection produce the intended entities       | one probe or a geometry run | entity counts, `.mphtxt`, named-selection sizes   |
| small solve      | does this API choice change the solution in the intended direction    | minutes                     | a minimal analytic model, one exported scalar     |
| full integration | is the composed model right within tolerance                          | minutes to hours            | the case CSV and its verification script          |

- A claim about an API string needs contract plus a small solve, never the full case; a claim about the composed model needs the full case.
- `ProbeSuite` establishes the `order_*` contract, while `SmPlateHoleStationary` shows the numerical effect of one order choice.
- Define the acceptance threshold while designing the model, before the first batch run.
- Running a level above what the claim needs adds wall time, not evidence.

Evidence: `ProbeSuite` (`physics.shape_order`), `SmPlateHoleStationary` (Kt 3.08 at quadratic versus 1.68 at first order); COMSOL 6.2.

## Analytic versus physical tier

A case is analytic when an independent closed-form solution exists, and physical when acceptance has to rest on reasonableness instead.

| Tier     | Reference solution                                                                        | Acceptance                                                                                               | Directory            |
| -------- | ----------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- | -------------------- |
| analytic | closed-form field, Bessel or Fourier series, variable transform, Fabry-Pérot S-parameters | pointwise or shape comparison at a stated tolerance                                                      | `examples/analytic/` |
| physical | none (complex geometry, or a build baseline)                                              | imposed boundary values, field ranges, symmetry, conservation, constitutive identities, mesh convergence | `examples/physical/` |

- Prefer the analytic tier whenever a solution is available; the physical tier is the fallback, not the default.
- A new case with only a plausible-looking field belongs in `physical`, and its acceptance list must still be written down.
- The tier is recorded once, in the case registry, and decides which verification script runs.

Evidence: the analytic and physical tiers as exercised by `EcSquareStationary` and `EcTSmBusbarStationary`; COMSOL 6.2.

## Independent-check strategies

Use the strongest available reference first, and add the cheaper invariants even when an analytic comparison exists.

```python
headers, rows = load_csv(csv_path)
arr = np.array(rows, dtype=float)
r = np.hypot(arr[:, 0], arr[:, 1])
mid = np.abs(arr[:, 2]) < 0.02                 # mid-plane samples only
dev = np.abs(arr[mid, 4] - analytic_T(r[mid]))
checks.append(check("T_core_profile", dev.max() < 3.0, round(dev.max(), 3), "< 3 K", "K"))
```

- Compare against an analytical solution when geometry and boundary conditions allow it.
- Check imposed boundary values and physically valid ranges.
- Check symmetry, conservation, and constitutive identities.
- For discretization-sensitive results, compare two meshes instead of one.
- The exported CSV is the check's input, so export the coordinates and fields the comparison needs.
- The report gate is stricter than the checks: it returns PASS only when the CSV is non-empty, contains no NaN or Inf, and every check is true.

Evidence: `EcTCylinderStationary` (mid-plane profile and report gate), `SmPlateHoleStationary`; COMSOL 6.2.

## Clean-zone pointwise comparison

Compare the analytic profile only where its premises hold, and exclude the boundary layers by name in the script.

```python
sigma_inf = 1e6                                    # Pa, far-field stress
x, y, sxy = arr[:, 0], arr[:, 1], arr[:, 5] / sigma_inf
a = 0.05                                           # hole radius
clean = (np.abs(y) < 0.02 * a) & (x > 0.08) & (x < 0.45)
rel = np.abs(sxy[clean])
checks.append(check("sym_xy0", rel.max() <= 0.05, round(rel.max(), 4), "<= 0.05", ""))
```

- Saint-Venant end effects, hole-edge singularities, and load-edge corners are excluded before the comparison, not tolerated afterwards.
- The excluded band is chosen from where the premise holds; widening it until the check passes is a threshold relaxation in disguise.
- On `SmPlateHoleStationary` the clean zone is `x` from 0.08 to 0.45: below 0.08 the roller meets the curved hole rim, above 0.45 the load edge meets the symmetry line.
- Report the number of clean-zone samples; a zone with ten points proves little.
- State the denominator of a temperature tolerance. "10% or 5 K, whichever is larger" can mean 10%
  of the peak rise or of each local rise; the readings diverge where the field is nearly flat. On
  the fuse, 10% of the 1D peak rise allowed 8.49 K and passed at 6.61 K, while the strictest
  per-sample local ratio was 1.09. Gate on one reading and report the other.

Evidence: `SmPlateHoleStationary`; fuse probe (peak-rise versus local-rise tolerance); COMSOL 6.2.

## Shape-ratio fits with a fitted base value

Fit the amplitude from the finite-element solution and compare only the profile shape, so a base-temperature error cannot masquerade as a shape error.

```python
theta = T - t_inf
root = (z >= base_z) & (z < base_z + 1e-3)
theta_b = float(np.mean(theta[root]))          # fitted, not hardcoded
clean = (z >= base_z + 3 * thickness) & (z <= base_z + fin_h - 5 * thickness)
ratio_fe = theta[clean] / theta_b
ratio_an = cosh_ratio(z[clean] - base_z)
rel = np.abs(ratio_fe - ratio_an) / ratio_an
```

- Bound the fitted base value as well: it must land inside 0.95-1.05 of the imposed temperature rise, otherwise the fit is absorbing a boundary error.
- Fit only the amplitude; a shifted or scaled analytic profile is no longer the analytic profile.
- Design the case so the premise holds: low Biot number across the fin, and `mL` between 1 and 2 so the fin cools without over-cooling.
- Explicit downgrade trigger: if the shape mismatch exceeds about 15% even after the low-Bi design, the case moves to the physical tier with imposed-boundary, monotonicity, and range checks only.

Evidence: an isolated-fin cosh profile measured on 6.2, 2026-12-04 (8% clean-zone tolerance).

## Degenerate-pair eigenvalue checks

For a square-section cantilever, assert the two lowest eigenfrequencies equal the analytic fundamental and identify each mode's bending axis from the exported field.

```python
freqs = np.sort(np.array([row[1] for row in rows]))
for i, label in [(0, "f1_deg1"), (1, "f1_deg2")]:
    f = float(freqs[i])
    checks.append(check(label, 0.92 * F1 <= f <= 1.08 * F1, round(f, 2), "within 8% of f1", "Hz"))
tip = modes[modes[:, 0] > L - 0.1]
axes = ["y" if np.abs(tip[:, 3 + m * 3 + 1]).mean() > np.abs(tip[:, 3 + m * 3 + 2]).mean() else "z"
        for m in range(2)]
checks.append(check("shape_identified", axes[0] != axes[1], axes, "orthogonal bending pair", ""))
```

- Assert both lowest frequencies against the same analytic `f1`; that is the degenerate pair, and it does not depend on solver ordering.
- Classify the mode by its dominant displacement component in the exported modes file, never by mode index.
- The next pair is checked in a wider band (0.85-1.15 of `f2`) and reported separately, because it needs mesh resolution.
- On `SmCantileverEigenfrequency` the analytic values are 36.19 Hz and 226.7 Hz, ratio 6.267, following Euler-Bernoulli `f_n`.

Evidence: `SmCantileverEigenfrequency`; COMSOL 6.2.

## Test the premise, not the threshold

When a check lands near its tolerance, measure the premise the analytic solution assumes before relaxing anything.

- On `EcTCylinderStationary` the mid-plane profile missed by 3.08 K at `L = 1 m` only because the end-face cooling premise did not hold; the same check at `L = 2 m` reads 0.27 K against a 3 K threshold, a tenfold margin.
- The earlier pass had been two errors cancelling: a 0.15 K ambient offset against a 3.1 K end-face deficit. That is exactly the state a threshold must not accept.
- Lengthening the domain, lowering the Biot number, or moving the clean zone changes the premise; changing the threshold hides it.
- Record the measured premise value next to the check so a later run can tell which side of the tolerance it sits on.

Evidence: `EcTCylinderStationary` (`r2 = 0.3 m`, `L` changed from 1 m to 2 m), COMSOL 6.2.

## Volume averages are not arithmetic node means

The arithmetic mean of sampled field values is not a volume average, and the difference is first order on a non-uniform mesh.

```text
(1/N) * sum(T_i)  !=  (1/|V|) * integral_V T dV
```

- Get the average from a coupling operator evaluated by `EvalGlobal` (see results.md), not from an arithmetic mean over exported nodes and not from an `AvVolume` node, which returns zeros in batch.
- An element-volume-weighted sum over the exported mesh is the offline fallback; it needs the element volumes, which a node-wise `Data` export does not carry.
- The difference does not vanish under refinement while the mesh stays non-uniform, so more elements do not rescue a plain mean.
- Reserve plain means for quantities that are constant by construction: an imposed Dirichlet value, or a boundary flux that is uniform by symmetry.
- A face mean over nodes is legitimate when symmetry makes the face value uniform; that reason, not the fact that a face is a surface, is what licenses it. Even then the native boundary average is cheaper to defend.
- Compare each native average against the analytic value, not against another native output. A check such as `sigma_x = -E alpha (<T> - Tref)` reads both numbers from COMSOL, so a degenerate solution with zero stress and the initial temperature satisfies it; on `EcTSmCubeTransient` the analytic mean temperature is a one-line Fourier-series term.

Evidence: `EcTSmCubeTransient` (native volume averages checked against the analytic mean for `sigma_x = -E alpha (<T> - Tref)`; the degenerate zero-stress case fails both the mean-temperature and stress checks), `ProbeSuite` (`thermal.native_results`: volume average 348.15 K, integral 0.34815 K\*m^3); COMSOL 6.2, 2026-12-04.

## Export deliberately

Export the values the check will consume, at the entity dimension and dataset where they are defined.

```java
model.result().export().create("data1", "Data");
model.result().export("data1").set("data", "dset1");
model.result().export("data1").set("expr", new String[] {"T"});
model.result().export("data1").set("filename", csv);
model.result().export("data1").run();
```

- Export values valid for the selected dataset and entity dimension; do not use a global evaluation for a domain-only expression.
- Save enough coordinates, time values, domain identifiers, and fields to reproduce the check offline.
- A `Data` export writes one row per mesh **vertex**, with the coordinate columns (`x,y` or `X,Y`; the case varies, so parse case-insensitively) then one column per expression; a vertex CSV can miss a quadrature peak. `EvalGlobal.getReal()` is expression-major (one row per expression), a different layout.
- A derived value that builds and serializes can still return zeros in batch; use a coupling operator when the check needs an integral or an average.

Evidence: `EcTSmCubeTransient`, `EmwSlabSweepFrequency`; fuse probe (`Data` vertex peak below the
`Maximum` quadrature peak); COMSOL 6.2.

## A clean solve can still be a wrong model

A zero exit code and a plausible field do not prove the model; the failure modes below all solve cleanly and raise no warning.

- A default enum: a voltage terminal without an explicit `TerminalType="Voltage"` defaults to charge type and returns a trivial field.
- A legal but inert property: a convective `HeatFluxBoundary` accepts an ambient temperature that never enters the flux.
- A partial selection: a boolean splits a boundary into patches, and a feature covering one patch is off by roughly half with no error from COMSOL.
- A silent no-op: a mesh export on a model with no solved dataset raises nothing and writes no file.
- Detect these with independent numerical checks at the level the claim needs; the batch gate in `execution.md` only proves the files exist and the log is clean.
- A constitutive range: a linear elastic stress above yield is an upper bound, not a design stress. On the fuse the peak von Mises was 751 MPa against a 300-400 MPa yield; the one-way temperature and electric fields remain valid, but the stress must be reported as elastic-only. Check the peak against yield before presenting it.

Evidence: `EcSquareStationary`, the `HeatFluxBoundary` probe, `SmPlateHoleStationary`; fuse probe
(751 MPa peak versus 300-400 MPa yield); COMSOL 6.2.
