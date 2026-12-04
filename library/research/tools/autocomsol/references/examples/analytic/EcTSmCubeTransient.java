import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Locale;

/**
 * Transient electric-thermal-structural coupling in a cube: a 1D slab in disguise.
 *
 * <p>A 0.2 m cube carries a voltage between its x faces, so the current density and the Joule heat
 * sigma*(V0/L)^2 are uniform. Both x faces are convective, the other faces are insulated, and the
 * temperature therefore depends on x only, starting at Tinf. The closed form is the steady parabola
 * plus a Fourier cosine series with Robin eigenvalues; the clamped-bar stress follows the volume
 * average temperature, sigma_x = -E alpha (<T> - Tref).
 *
 * <p>The two x faces are box selections bound by name, the single domain is published by the block
 * feature and reused by the thermal-expansion coupling and the rigid-motion constraint, and an
 * Average coupling operator supplies the volume average temperature and stress. The averages are
 * written per time step from an EvalGlobal node: the volume average is what the clamped-bar stress
 * follows, and an arithmetic mean over exported nodes would not be a volume average.
 */
public class EcTSmCubeTransient {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("L", "0.2[m]", "cube side");
        model.param().set("V0", "0.02[V]", "applied voltage");
        model.param().set("sigma", "1e6[S/m]", "electric conductivity");
        model.param().set("k", "50[W/(m*K)]", "thermal conductivity");
        model.param().set("Tinf", "293[K]", "ambient temperature");
        model.param().set("h_conv", "200[W/(m^2*K)]", "convective coefficient");
        model.param().set("rho_val", "7850[kg/m^3]", "density");
        model.param().set("Cp_val", "500[J/(kg*K)]", "heat capacity");
        model.param().set("E", "200[GPa]", "Young's modulus");
        model.param().set("nu", "0.3", "Poisson ratio");
        model.param().set("alpha", "1.2e-5[1/K]", "expansion coefficient");
        model.param().set("Tref", "293[K]", "strain reference temperature");
        model.param().set("Q0", "sigma*(V0/L)^2", "volumetric Joule heat");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 3);
        model.component(comp).geom("geom1").create("blk1", "Block");
        model.component(comp).geom("geom1").feature("blk1")
                .set("size", new String[] {"L", "L", "L"});
        model.component(comp).geom("geom1").feature("blk1")
                .set("pos", new String[] {"-L/2", "-L/2", "-L/2"});
        model.component(comp).geom("geom1").feature("blk1").set("selresult", "on");
        model.component(comp).geom("geom1").run();

        SelectionFeature xPlus = faceAtX(model, comp, "x_plus", "L/2");
        SelectionFeature xMinus = faceAtX(model, comp, "x_minus", "-L/2");
        System.out.println("X_PLUS " + Arrays.toString(xPlus.entities()));
        System.out.println("X_MINUS " + Arrays.toString(xMinus.entities()));

        model.component(comp).material().create("mat1", "Common");
        model.component(comp).material("mat1").propertyGroup("def")
                .set("electricconductivity", new String[][] {{"sigma"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("relpermittivity", new String[][] {{"1"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("thermalconductivity", new String[][] {{"k"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("density", new String[][] {{"rho_val"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("heatcapacity", new String[][] {{"Cp_val"}});
        model.component(comp).material("mat1").propertyGroup("def").set(
                "thermalexpansioncoefficient",
                new String[] {"alpha", "0", "0", "0", "alpha", "0", "0", "0", "alpha"});

        model.component(comp).physics().create("ec", "ConductiveMedia", "geom1");
        model.component(comp).physics().create("ht", "HeatTransfer", "geom1");
        model.component(comp).physics("ht").feature("init1").set("T", "Tinf");
        model.component(comp).physics().create("solid", "SolidMechanics", "geom1");
        model.component(comp).physics("solid").feature("lemm1").set("E_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("E", "E");
        model.component(comp).physics("solid").feature("lemm1").set("nu_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("nu", "nu");

        model.component(comp).physics("ec").create("term1", "Terminal", 2);
        model.component(comp).physics("ec").feature("term1").selection().named("x_plus");
        model.component(comp).physics("ec").feature("term1").set("TerminalType", "Voltage");
        model.component(comp).physics("ec").feature("term1").set("V0", "V0");
        model.component(comp).physics("ec").create("gnd1", "Ground", 2);
        model.component(comp).physics("ec").feature("gnd1").selection().named("x_minus");

        for (String[] pair : new String[][] {{"hf_xp", "x_plus"}, {"hf_xm", "x_minus"}}) {
            model.component(comp).physics("ht").create(pair[0], "HeatFluxBoundary", 2);
            model.component(comp).physics("ht").feature(pair[0]).selection().named(pair[1]);
            model.component(comp).physics("ht").feature(pair[0])
                    .set("HeatFluxType", "ConvectiveHeatFlux");
            model.component(comp).physics("ht").feature(pair[0]).set("Text", "Tinf");
            model.component(comp).physics("ht").feature(pair[0]).set("h", "h_conv");
        }

        model.component(comp).multiphysics().create("emh1", "ElectromagneticHeating");
        model.component(comp).multiphysics("emh1").set("EMHeat_physics", "ec");
        model.component(comp).multiphysics("emh1").set("Heat_physics", "ht");

        model.component(comp).multiphysics().create("te1", "ThermalExpansion");
        model.component(comp).multiphysics("te1").selection().named("geom1_blk1_dom");
        model.component(comp).multiphysics("te1").set("Heat_physics", "ht");
        model.component(comp).multiphysics("te1").set("Solid_physics", "solid");
        model.component(comp).multiphysics("te1")
                .set("minput_strainreferencetemperature_src", "userdef");
        model.component(comp).multiphysics("te1").set("minput_strainreferencetemperature", "Tref");

        model.component(comp).cpl().create("aveop1", "Average");
        model.component(comp).cpl("aveop1").selection().named("geom1_blk1_dom");

        model.component(comp).physics("solid").create("roll_xp", "Roller", 2);
        model.component(comp).physics("solid").feature("roll_xp").selection().named("x_plus");
        model.component(comp).physics("solid").create("roll_xm", "Roller", 2);
        model.component(comp).physics("solid").feature("roll_xm").selection().named("x_minus");
        model.component(comp).physics("solid").create("rms1", "RigidMotionSuppression", 3);
        model.component(comp).physics("solid").feature("rms1").selection()
                .named("geom1_blk1_dom");

        model.component(comp).mesh().create("mesh1");
        model.component(comp).mesh("mesh1").autoMeshSize(4);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("time", "Transient");
        model.study("std1").feature("time").set("tlist",
                "range(0,100[s],500[s]) range(1000,1000,2000[s]) range(4000,2000,6000[s])");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "EcTSmCubeTransient.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set(
                "expr", new String[] {"V", "T", "solid.sx", "solid.sy", "solid.sz"});
        model.result().export("data1").run();

        String avgOut = args.length > 2 ? args[2] : "EcTSmCubeTransient.averages.csv";
        writeAverages(model, avgOut);

        model.save(args.length > 0 ? args[0] : "EcTSmCubeTransient.mph");
        System.out.println("EC_T_SM_CUBE_OK");
    }

    /**
     * Writes the native volume averages per time step from an EvalGlobal node.
     *
     * <p>getReal() is expression-major: one row per expression and one column per time step, so
     * the row index is the expression and the column index is the step. The temperature and the
     * three stress components share one Average coupling; the last expression is the volume
     * standard deviation of sigma_x, computed from the same operator.
     */
    private static void writeAverages(Model model, String path) throws Exception {
        String[] expr = {
            "t",
            "aveop1(T)",
            "aveop1(solid.sx)",
            "aveop1(solid.sy)",
            "aveop1(solid.sz)",
            "sqrt(aveop1(solid.sx^2)-aveop1(solid.sx)^2)",
        };
        model.result().numerical().create("gev1", "EvalGlobal");
        model.result().numerical("gev1").set("data", "dset1");
        model.result().numerical("gev1").set("expr", expr);
        model.result().numerical("gev1").run();
        double[][] table = model.result().numerical("gev1").getReal();
        if (table.length != expr.length) {
            throw new IllegalStateException(
                    "EvalGlobal returned " + table.length + " rows for " + expr.length + " expressions");
        }
        try (PrintWriter out = new PrintWriter(path, "UTF-8")) {
            out.println("time_s,Tavg_K,sxavg_Pa,syavg_Pa,szavg_Pa,sxstd_Pa");
            for (int i = 0; i < table[0].length; i++) {
                out.printf(Locale.ROOT, "%.9g,%.9g,%.9g,%.9g,%.9g,%.9g%n",
                        table[0][i], table[1][i], table[2][i],
                        table[3][i], table[4][i], table[5][i]);
            }
        }
    }

    /** Selects the planar face at x with full containment. */
    private static SelectionFeature faceAtX(Model model, String comp, String tag, String x) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("xmin", "(" + x + ")-1e-6[m]");
        sel.set("xmax", "(" + x + ")+1e-6[m]");
        sel.set("ymin", "-L");
        sel.set("ymax", "L");
        sel.set("zmin", "-L");
        sel.set("zmax", "L");
        sel.set("condition", "inside");
        return sel;
    }
}
