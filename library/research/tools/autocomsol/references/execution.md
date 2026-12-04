# Execution: compile, batch, and judge a run

Compile against the toolchain that belongs to the installation, run it unattended, and treat the exit code as one gate among several.

## Compile with the COMSOL toolchain

The class must be bytecode the COMSOL JRE accepts, so compile with the javac shipped inside the installation, against the public API jar.

```bash
COMSOL_ROOT="D:/Program Files/COMSOL/COMSOL62/Multiphysics"
JAVAC="$COMSOL_ROOT/java/win64/jre/bin/javac.exe"
API_JAR=$(ls "$COMSOL_ROOT"/plugins/com.comsol.api_*.jar)

"$JAVAC" -encoding UTF-8 -cp "$API_JAR" -d build/classes EcSquareStationary.java
```

| Route           | Command                                                   | Use when                                                 |
| --------------- | --------------------------------------------------------- | -------------------------------------------------------- |
| bundled javac   | `javac -cp <api.jar> -d <outdir> ...`                     | you need an explicit output directory or extra classpath |
| `comsolcompile` | `comsolcompile -classpathadd <extra> -encoding UTF-8 ...` | a one-off compile next to the source                     |

- A system JDK 23 emits class-file version 67; the bundled JRE 11 rejects it with "only recognizes up to 55.0", so there is no fallback to a newer JDK.
- `-d` must put `<Class>.class` directly in the build directory: the examples sit in the default package, and `comsolbatch -inputfile` is handed that exact file.
- Pass `-encoding UTF-8`; the sources carry non-ASCII comment text.
- The public API jar is `<root>/plugins/com.comsol.api_*.jar`; it is the only classpath entry the examples need. `comsolcompile` resolves the OSGi class path itself and `-classpathadd` only adds external entries.
- The COMSOL root is derived from the `comsolcompile` location (two directories above `bin/win64`), so it follows whatever `COMSOL_COMPILE` points at.
- Quote every path that may contain spaces.

Evidence: the version-55 rejection on 6.2 when compiling with a system JDK 23; `EcSquareStationary` compiled by both routes; COMSOL 6.2.

## Run a compiled class with comsolbatch

`comsolbatch` loads one class or model, runs in the foreground, and writes diagnostics to stdout and to the batch log.

```bash
comsolbatch \
  -inputfile build/classes/EcSquareStationary.class \
  -outputfile runs/EcSquareStationary/out.mph \
  -batchlog runs/EcSquareStationary/batch.log \
  -np 8 -stoptime 600 \
  "runs/EcSquareStationary/EcSquareStationary.mph" \
  "runs/EcSquareStationary/field.csv"
```

- Arguments after the options go to the model: `args[0]` is the MPH path, `args[1]` the CSV path, later arguments are case-specific.
- `-outputfile X.mph` also writes `X_Model.mph`, with the model tag appended; both files appear in the run directory.
- A batch class must be `public` with `public static void main(String[] args)`.
- The reference cases run their own study inside `main`; `-study` is for an input model that already carries one.

Evidence: any reference case run through `comsolbatch`; COMSOL 6.2.

## Batch options that matter

| Option                | Effect         | Constraint                                                             |
| --------------------- | -------------- | ---------------------------------------------------------------------- |
| `-inputfile <path>`   | batch input    | `.class` (compiled model) or `.mph` (saved model)                      |
| `-outputfile <X>.mph` | saved result   | additionally writes `<X>_Model.mph`                                    |
| `-batchlog <path>`    | batch log      | the file the pass gate scans; a missing log is itself a failure signal |
| `-stoptime <seconds>` | wall-clock cap | pass a value above the expected solve time                             |
| `-np <cores>`         | solver cores   | numeric only, see the next section                                     |
| `-study <name>`       | study to run   | for an input model that already carries studies                        |
| `-nosave`, `-norun`   | test only      | skip the save, skip the solve                                          |

- Parametric sweep, named-job, method-call and recovery options exist; the reference cases do not use them, so they are outside this file's evidence.
- `-nosave` and `-norun` exist to shorten a test cycle; a run judged by the success criteria below must not use them.
- `comsolbatch.ini` fixes `-Xmx2g`: a heavy three-physics case can run out of memory in LU factorization.

Evidence: `comsolbatch -h` on 6.2 and the reference cases that use the first five options; COMSOL 6.2.

## The -np numeric-only rule

`-np` must be an explicit core count because any other token is injected into the JVM options and kills the launch before COMSOL writes anything.

- Default to `min(8, os.cpu_count())`; let an environment variable override it.
- A non-numeric value such as `auto` becomes an illegal JVM option (`-XX:ParallelGCThreads=auto`); the process dies before the batch log exists, which then looks like a missing export rather than a launch failure.
- Validate the value before starting the batch, not after interpreting the missing artefacts.
- Small cases are slightly slower with many cores; the largest reference case (`EcTSmCubeTransient`) takes about 290 s on 8 cores.
- Cases run one at a time because one process peaks near 4 GB; only the solver threads inside a case are parallel.

Evidence: a launch with `-np auto` on 6.2 dies before writing the batch log; `EcTSmCubeTransient` at `-np 8`.

## Decode subprocess output with the host locale

The native launchers print in the console codepage, so decode their pipes with the host locale and replace undecodable bytes.

```python
proc = subprocess.run(
    cmd,
    capture_output=True,
    text=True,
    encoding=locale.getencoding(),
    errors="replace",
)
```

- A Chinese Windows install prints GBK diagnostics; a hard-coded UTF-8 decode mangles them.
- Under a UTF-8 Python mode (`PYTHONUTF8=1`) a strict UTF-8 decode raises in the reader thread and the compile or batch diagnostics are lost silently.
- `errors="replace"` keeps the log readable; write the decoded text back out as UTF-8.
- Apply the same rule to the compile step and to the verification subprocess, not only to `comsolbatch`.

Evidence: `comsolbatch` diagnostics on Chinese Windows, 6.2.

## Java main argument contract

The model's `main` receives fixed positional arguments, so a case can be run from a shell or from a runner without any other configuration.

```java
public static void main(String[] args) throws Exception {
    Model model = ModelUtil.create("Model");
    // build, mesh, and solve here

    String mph = args.length > 0 ? args[0] : "Model.mph";
    String csv = args.length > 1 ? args[1] : "field.csv";
    exportField(model, csv);          // result().export() on the solved dataset
    model.save(mph);                  // save() without a path fails
}
```

- `args[0]` is the MPH path to save, `args[1]` the field CSV path; later arguments are case-specific extra outputs.
- Declare an extra output where the caller can see it, so a missing file is a failure and not a silent partial pass.
- Pass absolute paths inside a fresh run directory; a relative path writes wherever the process happens to start.
- `model.save()` with no path raises "No filename given."; always save with a path.
- The class must be public, in the default package, with a `String[]` main.

Evidence: every reference case; COMSOL 6.2.

## Batch success criteria

A batch run counts as successful only when every gate below passes on this run's artefacts.

| Gate        | Concrete check                                                            |
| ----------- | ------------------------------------------------------------------------- |
| compilation | expected `<Class>.class` exists and javac returned 0                      |
| batch       | `comsolbatch` returned 0                                                  |
| log         | batch log exists and contains no error banner or failure marker           |
| artefacts   | the expected MPH, the exported CSV, and every declared extra output exist |
| numerics    | the case verification script exits 0 with `overall_status` PASS           |

- The error banner is `/*****Error********/`; match the banner, not the word "error", because "error estimates" is ordinary solver output.
- **A thrown exception does not change the exit code.** COMSOL prints the banner, saves the partial model, and still returns 0; a class that throws right after `ModelUtil.create` also leaves no MPH and no CSV. Both the banner and the artefact check are therefore load-bearing.
- A missing batch log is itself a failure: the launcher died before writing it.
- A solver can exit cleanly while returning a trivial field caused by a wrong selection or terminal definition; detect that with the numerical checks, not with the exit code.
- The gates are the same for a full case and for a probe suite; only the artefact list and the numerical check differ. The lab runner (`lab/run.py`) applies exactly this list in one place for `sweep` and `probes`.

Evidence: a class that throws after `ModelUtil.create` exits 0 with the banner and writes no MPH (COMSOL 6.2, 2026-12-04); `ProbeSuite` prints `PROBES PASS` only on a clean run.
