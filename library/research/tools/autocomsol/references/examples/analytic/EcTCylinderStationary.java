import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Steady electro-thermal coupling in a two-material coaxial cylinder.
 *
 * <p>A conductive core (r1) carries the current, an insulating shell (r1..r2) conducts heat only.
 * The top face is a voltage terminal at V0, the bottom face is grounded, and every exterior face
 * is convective at Tinf. Joule heating Q1 = sigma1 * (V0 / L)^2 is uniform in the core, so the
 * mid-plane has a closed-form radial solution: a parabola in the core and a logarithm in the shell.
 *
 * <p>The mid-plane solution assumes the end faces do not perturb it. That premise is measurable:
 * at L = 1 m (L/D = 3.3) the core mid-plane came out 2.9-3.1 K low on a 3 K criterion; at L = 2 m
 * (V0 doubled so E and Q1 stay fixed) the same deviation is 0.24-0.27 K.
 *
 * <p>Materials are bound to geometry-origin selections published by the two geometry features, and
 * the end faces and the outer wall are native box/cylinder selections; no entity number is
 * classified in Java.
 */
public class EcTCylinderStationary {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("r1", "0.15[m]", "core radius");
        model.param().set("r2", "0.3[m]", "shell outer radius");
        model.param().set("L", "2[m]", "cylinder height");
        model.param().set("V0", "0.6[V]", "applied voltage");
        model.param().set("sigma1", "1e6[S/m]", "core conductivity");
        model.param().set("sigma2", "1e-8[S/m]", "shell conductivity");
        model.param().set("k1", "15[W/(m*K)]", "core conductivity");
        model.param().set("k2", "30[W/(m*K)]", "shell conductivity");
        model.param().set("Tinf", "293[K]", "ambient temperature");
        model.param().set("h_conv", "200[W/(m^2*K)]", "heat transfer coefficient");
        model.param().set("rho1", "8500[kg/m^3]", "core density");
        model.param().set("Cp1", "450[J/(kg*K)]", "core heat capacity");
        model.param().set("rho2", "3900[kg/m^3]", "shell density");
        model.param().set("Cp2", "880[J/(kg*K)]", "shell heat capacity");
        model.param().set("Q1", "sigma1*(V0/L)^2", "core Joule heating");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 3);
        model.component(comp).geom("geom1").create("cyl_out", "Cylinder");
        model.component(comp).geom("geom1").feature("cyl_out").set("r", "r2");
        model.component(comp).geom("geom1").feature("cyl_out").set("h", "L");
        model.component(comp).geom("geom1").feature("cyl_out")
                .set("pos", new String[] {"0", "0", "-L/2"});
        model.component(comp).geom("geom1").create("cyl_rm", "Cylinder");
        model.component(comp).geom("geom1").feature("cyl_rm").set("r", "r1");
        model.component(comp).geom("geom1").feature("cyl_rm").set("h", "L");
        model.component(comp).geom("geom1").feature("cyl_rm")
                .set("pos", new String[] {"0", "0", "-L/2"});
        model.component(comp).geom("geom1").create("diff1", "Difference");
        model.component(comp).geom("geom1").feature("diff1").selection("input")
                .set(new String[] {"cyl_out"});
        model.component(comp).geom("geom1").feature("diff1").selection("input2")
                .set(new String[] {"cyl_rm"});
        model.component(comp).geom("geom1").create("cyl_core", "Cylinder");
        model.component(comp).geom("geom1").feature("cyl_core").set("r", "r1");
        model.component(comp).geom("geom1").feature("cyl_core").set("h", "L");
        model.component(comp).geom("geom1").feature("cyl_core")
                .set("pos", new String[] {"0", "0", "-L/2"});

        // Publish each feature's own domain, so the materials follow the geometry intent.
        model.component(comp).geom("geom1").feature("diff1").set("selresult", "on");
        model.component(comp).geom("geom1").feature("cyl_core").set("selresult", "on");
        model.component(comp).geom("geom1").run();

        SelectionFeature top = faceAtZ(model, comp, "top", "L/2");
        SelectionFeature bottom = faceAtZ(model, comp, "bottom", "-L/2");
        // A cylindrical shell selection also captures caps whose rim lies on the wall radius, so the
        // end faces have to be subtracted to leave the wall alone.
        wallAtR(model, comp, "wall_raw", "r2");
        SelectionFeature caps = model.component(comp).selection().create("caps", "Union");
        caps.set("entitydim", "2");
        caps.set("input", new String[] {"top", "bottom"});
        SelectionFeature wall = model.component(comp).selection().create("wall", "Difference");
        wall.set("entitydim", "2");
        wall.set("add", new String[] {"wall_raw"});
        wall.set("subtract", new String[] {"caps"});
        System.out.println("TOP " + Arrays.toString(top.entities()));
        System.out.println("BOTTOM " + Arrays.toString(bottom.entities()));
        System.out.println("WALL " + Arrays.toString(wall.entities()));

        model.component(comp).material().create("mat_core", "Common");
        model.component(comp).material("mat_core").selection().named("geom1_cyl_core_dom");
        model.component(comp).material("mat_core").propertyGroup("def")
                .set("electricconductivity", new String[][] {{"sigma1"}});
        model.component(comp).material("mat_core").propertyGroup("def")
                .set("relpermittivity", new String[][] {{"1"}});
        model.component(comp).material("mat_core").propertyGroup("def")
                .set("thermalconductivity", new String[][] {{"k1"}});
        model.component(comp).material("mat_core").propertyGroup("def")
                .set("density", new String[][] {{"rho1"}});
        model.component(comp).material("mat_core").propertyGroup("def")
                .set("heatcapacity", new String[][] {{"Cp1"}});

        model.component(comp).material().create("mat_shell", "Common");
        model.component(comp).material("mat_shell").selection().named("geom1_diff1_dom");
        model.component(comp).material("mat_shell").propertyGroup("def")
                .set("electricconductivity", new String[][] {{"sigma2"}});
        model.component(comp).material("mat_shell").propertyGroup("def")
                .set("relpermittivity", new String[][] {{"1"}});
        model.component(comp).material("mat_shell").propertyGroup("def")
                .set("thermalconductivity", new String[][] {{"k2"}});
        model.component(comp).material("mat_shell").propertyGroup("def")
                .set("density", new String[][] {{"rho2"}});
        model.component(comp).material("mat_shell").propertyGroup("def")
                .set("heatcapacity", new String[][] {{"Cp2"}});
        System.out.println("CORE_DOMAINS "
                + Arrays.toString(model.component(comp).material("mat_core").selection().entities()));
        System.out.println("SHELL_DOMAINS "
                + Arrays.toString(model.component(comp).material("mat_shell").selection().entities()));

        model.component(comp).physics().create("ec", "ConductiveMedia", "geom1");
        model.component(comp).physics().create("ht", "HeatTransfer", "geom1");

        model.component(comp).physics("ec").create("term1", "Terminal", 2);
        model.component(comp).physics("ec").feature("term1").selection().named("top");
        model.component(comp).physics("ec").feature("term1").set("TerminalType", "Voltage");
        model.component(comp).physics("ec").feature("term1").set("V0", "V0");
        model.component(comp).physics("ec").create("gnd1", "Ground", 2);
        model.component(comp).physics("ec").feature("gnd1").selection().named("bottom");

        for (String[] pair : new String[][] {
            {"hf_wall", "wall"}, {"hf_top", "top"}, {"hf_bottom", "bottom"}}) {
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

        model.component(comp).mesh().create("mesh1");
        model.component(comp).mesh("mesh1").autoMeshSize(2);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("stat", "Stationary");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "EcTCylinderStationary.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set("expr", new String[] {"V", "T", "ec.normJ"});
        model.result().export("data1").run();

        model.save(args.length > 0 ? args[0] : "EcTCylinderStationary.mph");
        System.out.println("EC_T_CYLINDER_OK");
    }

    /** Selects the planar face at z by a thin box with full containment. */
    private static SelectionFeature faceAtZ(Model model, String comp, String tag, String z) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("zmin", "(" + z + ")-1e-6[m]");
        sel.set("zmax", "(" + z + ")+1e-6[m]");
        sel.set("xmin", "-2*r2");
        sel.set("xmax", "2*r2");
        sel.set("ymin", "-2*r2");
        sel.set("ymax", "2*r2");
        sel.set("condition", "inside");
        return sel;
    }

    /** Selects the cylindrical wall at radius r by a thin cylindrical shell. */
    private static SelectionFeature wallAtR(Model model, String comp, String tag, String r) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Cylinder");
        sel.set("entitydim", "2");
        sel.set("pos", new String[] {"0", "0", "-L/2"});
        sel.set("axis", new String[] {"0", "0", "1"});
        sel.set("r", "(" + r + ")+1e-6[m]");
        sel.set("rin", "(" + r + ")-1e-6[m]");
        sel.set("top", "L");
        sel.set("bottom", "0");
        return sel;
    }
}
