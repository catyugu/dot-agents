import com.comsol.model.Material;
import com.comsol.model.MeshFeature;
import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Locale;

/**
 * Steady electric-thermal-structural coupling in an L-shaped copper busbar with titanium bolts.
 *
 * <p>An L-shaped section is drawn on an xz work plane, filleted, extruded to the busbar width, and
 * pierced by three titanium bolts; Form Union keeps the material interfaces, leaving seven domains
 * (one busbar, six bolt segments). The vertical bolt's outer end is the voltage terminal, the two
 * horizontal bolt ends are grounded, every outer face is convective, and the three bolt ends are
 * fixed.
 *
 * <p>Nothing here is classified by entity number. The busbar and the bolts are geometry-origin
 * selections published by their own features (a cumulative selection aggregates the three bolts),
 * the bolt ends are planar box selections, and the convective set is the adjacent exterior boundary
 * set minus those bolt ends.
 */
public class EcTSmBusbarStationary {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("L", "9[cm]", "busbar horizontal length");
        model.param().set("rad_1", "6[mm]", "bolt radius");
        model.param().set("tbb", "5[mm]", "busbar thickness");
        model.param().set("wbb", "5[cm]", "busbar width");
        model.param().set("H", "0.1[m]", "busbar section height");
        model.param().set("Vtot", "20[mV]", "terminal voltage");
        model.param().set("T0", "293.15[K]", "ambient and strain reference temperature");
        model.param().set("htc", "5[W/(m^2*K)]", "natural convection coefficient");
        model.param().set("mh", "6[mm]", "maximum mesh size");
        model.param().set("yc", "-wbb/2", "busbar centre on the y axis");
        model.param().set("xVert0", "L+tbb", "vertical bolt inner face");
        model.param().set("zVert", "0.05[m]", "vertical bolt centre height");
        model.param().set("xHorz", "L/2", "horizontal bolt x position");
        model.param().set("zHorz0", "tbb", "horizontal bolt inner face");
        model.param().set("yHalf", "wbb/4", "horizontal bolt half spacing");
        model.param().set("sigma_Cu", "5.998e7[S/m]", "copper conductivity");
        model.param().set("k_Cu", "400[W/(m*K)]", "copper conductivity");
        model.param().set("rho_Cu", "8700[kg/m^3]", "copper density");
        model.param().set("Cp_Cu", "385[J/(kg*K)]", "copper heat capacity");
        model.param().set("E_Cu", "110[GPa]", "copper Young modulus");
        model.param().set("nu_Cu", "0.35", "copper Poisson ratio");
        model.param().set("alpha_Cu", "17e-6[1/K]", "copper expansion coefficient");
        model.param().set("sigma_Ti", "7.407e5[S/m]", "titanium conductivity");
        model.param().set("k_Ti", "7.5[W/(m*K)]", "titanium conductivity");
        model.param().set("rho_Ti", "4940[kg/m^3]", "titanium density");
        model.param().set("Cp_Ti", "710[J/(kg*K)]", "titanium heat capacity");
        model.param().set("E_Ti", "105[GPa]", "titanium Young modulus");
        model.param().set("nu_Ti", "0.33", "titanium Poisson ratio");
        model.param().set("alpha_Ti", "7.06e-6[1/K]", "titanium expansion coefficient");

        model.component().create(comp, true);
        com.comsol.model.GeomSequence geom = model.component(comp).geom().create("geom1", 3);

        // L-shaped section on the xz work plane, then extruded along the plane normal.
        geom.create("wp1", "WorkPlane");
        geom.feature("wp1").set("quickplane", "xz");
        com.comsol.model.GeomSequence plane = geom.feature("wp1").geom();
        plane.create("r1", "Rectangle");
        plane.feature("r1").set("size", new String[] {"L+2*tbb", "H"});
        plane.feature("r1").set("pos", new String[] {"0", "0"});
        plane.create("r2", "Rectangle");
        plane.feature("r2").set("size", new String[] {"L+tbb", "H-tbb"});
        plane.feature("r2").set("pos", new String[] {"0", "tbb"});
        plane.create("dif1", "Difference");
        plane.feature("dif1").selection("input").set(new String[] {"r1"});
        plane.feature("dif1").selection("input2").set(new String[] {"r2"});
        plane.create("fil1", "Fillet");
        plane.feature("fil1").selection("point").set("dif1(1)", new int[] {3});
        plane.feature("fil1").set("radius", "tbb");
        plane.create("fil2", "Fillet");
        plane.feature("fil2").selection("point").set("fil1(1)", new int[] {6});
        plane.feature("fil2").set("radius", "2*tbb");
        plane.run();

        geom.create("ext1", "Extrude");
        geom.feature("ext1").selection("input").set(new String[] {"wp1"});
        geom.feature("ext1").set("distance", "wbb");
        geom.run("ext1");

        // Three through bolts, protruding 2*tbb on the outer side only.
        geom.selection().create("csel_bolts", "CumulativeSelection");
        geom.create("cyl1", "Cylinder");
        geom.feature("cyl1").set("r", "rad_1");
        geom.feature("cyl1").set("h", "3*tbb");
        geom.feature("cyl1").set("pos", new String[] {"xVert0", "yc", "zVert"});
        geom.feature("cyl1").set("axis", new String[] {"1", "0", "0"});
        geom.feature("cyl1").set("contributeto", "csel_bolts");
        geom.create("cyl2", "Cylinder");
        geom.feature("cyl2").set("r", "rad_1");
        geom.feature("cyl2").set("h", "3*tbb");
        geom.feature("cyl2").set("pos", new String[] {"xHorz", "yc-yHalf", "zHorz0-3*tbb"});
        geom.feature("cyl2").set("axis", new String[] {"0", "0", "1"});
        geom.feature("cyl2").set("contributeto", "csel_bolts");
        geom.create("cyl3", "Cylinder");
        geom.feature("cyl3").set("r", "rad_1");
        geom.feature("cyl3").set("h", "3*tbb");
        geom.feature("cyl3").set("pos", new String[] {"xHorz", "yc+yHalf", "zHorz0-3*tbb"});
        geom.feature("cyl3").set("axis", new String[] {"0", "0", "1"});
        geom.feature("cyl3").set("contributeto", "csel_bolts");
        geom.create("uni1", "Union");
        geom.feature("uni1").selection("input")
                .set(new String[] {"ext1", "cyl1", "cyl2", "cyl3"});

        // Publish the busbar domain, the union of everything, and the bolt domains.
        geom.feature("ext1").set("selresult", "on");
        geom.feature("uni1").set("selresult", "on");
        geom.run();

        // Bolt ends: the vertical bolt protrudes along +x, the two horizontal bolts along -z.
        SelectionFeature high = faceAtX(model, comp, "high", "xVert0+3*tbb", "yc", "zVert", "rad_1");
        SelectionFeature ground = faceAtZ(model, comp, "ground", "zHorz0-3*tbb",
                "xHorz", "yc", "yHalf+rad_1", "rad_1");
        // Face counts are unambiguous; the domain sets are bound by name, so the solve itself shows
        // whether the copper and titanium regions came out right (different conductivity, different
        // Joule heating).
        System.out.println("HIGH " + Arrays.toString(high.entities()));
        System.out.println("GROUND " + Arrays.toString(ground.entities()));

        SelectionFeature fixed = model.component(comp).selection().create("fixed", "Union");
        fixed.set("entitydim", "2");
        fixed.set("input", new String[] {"high", "ground"});

        // The reaction probe: solid.RFx is zero on a Fixed face, while intop(solid.sx) is the
        // reaction. The scalar pair is written next to the field CSV for the verification script.
        model.component(comp).cpl().create("intop_fix", "Integration");
        model.component(comp).cpl("intop_fix").selection().named("fixed");

        SelectionFeature exterior = model.component(comp).selection().create("exterior", "Adjacent");
        exterior.set("entitydim", "3");
        exterior.set("outputdim", "2");
        exterior.set("input", new String[] {"geom1_uni1_dom"});
        exterior.set("exterior", "on");
        exterior.set("interior", "off");

        SelectionFeature conv = model.component(comp).selection().create("conv", "Difference");
        conv.set("entitydim", "2");
        conv.set("add", new String[] {"exterior"});
        conv.set("subtract", new String[] {"fixed"});
        System.out.println("EXTERIOR_FACES " + exterior.entities().length
                + " CONVECTION_FACES " + conv.entities().length);

        setMaterial(model, comp, "mat_Cu", "Copper", "geom1_ext1_dom",
                "sigma_Cu", "k_Cu", "rho_Cu", "Cp_Cu", "alpha_Cu", "E_Cu", "nu_Cu");
        setMaterial(model, comp, "mat_Ti", "Titanium beta-21S", "geom1_csel_bolts_dom",
                "sigma_Ti", "k_Ti", "rho_Ti", "Cp_Ti", "alpha_Ti", "E_Ti", "nu_Ti");

        model.component(comp).physics().create("ec", "ConductiveMedia", "geom1");
        model.component(comp).physics().create("ht", "HeatTransfer", "geom1");
        model.component(comp).physics().create("solid", "SolidMechanics", "geom1");

        model.component(comp).physics("ec").create("term1", "Terminal", 2);
        model.component(comp).physics("ec").feature("term1").selection().named("high");
        model.component(comp).physics("ec").feature("term1").set("TerminalType", "Voltage");
        model.component(comp).physics("ec").feature("term1").set("V0", "Vtot");
        model.component(comp).physics("ec").create("gnd1", "Ground", 2);
        model.component(comp).physics("ec").feature("gnd1").selection().named("ground");

        model.component(comp).physics("ht").create("hf1", "HeatFluxBoundary", 2);
        model.component(comp).physics("ht").feature("hf1").selection().named("conv");
        model.component(comp).physics("ht").feature("hf1").set("HeatFluxType", "ConvectiveHeatFlux");
        model.component(comp).physics("ht").feature("hf1").set("Text", "T0");
        model.component(comp).physics("ht").feature("hf1").set("h", "htc");

        model.component(comp).multiphysics().create("emh1", "ElectromagneticHeating");
        model.component(comp).multiphysics("emh1").set("EMHeat_physics", "ec");
        model.component(comp).multiphysics("emh1").set("Heat_physics", "ht");

        model.component(comp).physics("solid").feature("lemm1").set("E_mat", "from_mat");
        model.component(comp).physics("solid").feature("lemm1").set("nu_mat", "from_mat");
        model.component(comp).physics("solid").create("fix1", "Fixed", 2);
        model.component(comp).physics("solid").feature("fix1").selection().named("fixed");

        model.component(comp).multiphysics().create("te1", "ThermalExpansion");
        model.component(comp).multiphysics("te1").selection().named("geom1_uni1_dom");
        model.component(comp).multiphysics("te1").set("Heat_physics", "ht");
        model.component(comp).multiphysics("te1").set("Solid_physics", "solid");
        model.component(comp).multiphysics("te1")
                .set("minput_strainreferencetemperature_src", "userdef");
        model.component(comp).multiphysics("te1").set("minput_strainreferencetemperature", "T0");

        model.component(comp).mesh().create("mesh1");
        MeshFeature ftet1 = model.component(comp).mesh("mesh1").create("ftet1", "FreeTet");
        MeshFeature size1 = ftet1.create("size1", "Size");
        size1.set("custom", "on");
        size1.set("hmax", "mh");
        size1.set("hmin", "mh-mh/3");
        size1.set("hcurve", 0.2);
        size1.set("hgrad", 1.5);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("stat", "Stationary");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "EcTSmBusbarStationary.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set("expr", new String[] {
            "V", "T", "ec.normJ", "ec.Qrh", "solid.disp", "solid.mises",
            "solid.sx", "solid.sy", "solid.sz"});
        model.result().export("data1").run();

        String reactionOut = args.length > 2 ? args[2] : "EcTSmBusbarStationary.reactions.csv";
        model.result().numerical().create("gev_rf", "EvalGlobal");
        model.result().numerical("gev_rf").set("data", "dset1");
        model.result().numerical("gev_rf")
                .set("expr", new String[] {"intop_fix(solid.RFx)", "intop_fix(solid.sx)"});
        model.result().numerical("gev_rf").run();
        double[][] reaction = model.result().numerical("gev_rf").getReal();
        try (PrintWriter out = new PrintWriter(reactionOut, "UTF-8")) {
            out.println("rf_n,sx_n");
            out.printf(Locale.ROOT, "%.9g,%.9g%n", reaction[0][0], reaction[1][0]);
        }
        System.out.println("REACTION rf=" + reaction[0][0] + " sx=" + reaction[1][0]);

        model.save(args.length > 0 ? args[0] : "EcTSmBusbarStationary.mph");
        System.out.println("BUS_BAR_OK");
    }

    /** Selects the circular face on the plane x, centred at (y, z). */
    private static SelectionFeature faceAtX(Model model, String comp, String tag,
            String x, String y, String z, String r) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("xmin", "(" + x + ")-1e-7[m]");
        sel.set("xmax", "(" + x + ")+1e-7[m]");
        sel.set("ymin", "(" + y + ")-(" + r + ")-1[mm]");
        sel.set("ymax", "(" + y + ")+(" + r + ")+1[mm]");
        sel.set("zmin", "(" + z + ")-(" + r + ")-1[mm]");
        sel.set("zmax", "(" + z + ")+(" + r + ")+1[mm]");
        sel.set("condition", "inside");
        return sel;
    }

    /** Selects the two circular faces on the plane z, centred at y +/- half. */
    private static SelectionFeature faceAtZ(Model model, String comp, String tag,
            String z, String x, String y, String half, String r) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("zmin", "(" + z + ")-1e-7[m]");
        sel.set("zmax", "(" + z + ")+1e-7[m]");
        sel.set("xmin", "(" + x + ")-(" + r + ")-1[mm]");
        sel.set("xmax", "(" + x + ")+(" + r + ")+1[mm]");
        sel.set("ymin", "(" + y + ")-(" + half + ")-1[mm]");
        sel.set("ymax", "(" + y + ")+(" + half + ")+1[mm]");
        sel.set("condition", "inside");
        return sel;
    }

    /** Writes the electrical, thermal, expansion and elastic properties of one material. */
    private static void setMaterial(Model model, String comp, String tag, String name,
            String domainSelection, String sigma, String k, String rho, String cp,
            String alpha, String E, String nu) {
        model.component(comp).material().create(tag, "Common");
        Material mat = model.component(comp).material(tag);
        mat.label(name);
        mat.selection().named(domainSelection);
        mat.propertyGroup("def").set("electricconductivity", new String[][] {{sigma}});
        mat.propertyGroup("def").set("relpermittivity", new String[][] {{"1"}});
        mat.propertyGroup("def").set("thermalconductivity", new String[][] {{k}});
        mat.propertyGroup("def").set("density", new String[][] {{rho}});
        mat.propertyGroup("def").set("heatcapacity", new String[][] {{cp}});
        mat.propertyGroup("def").set("thermalexpansioncoefficient",
                new String[] {alpha, "0", "0", "0", alpha, "0", "0", "0", alpha});
        mat.materialModel().create("Enu", "YoungsModulusAndPoissonsRatio");
        mat.propertyGroup("Enu").set("E", new String[][] {{E}});
        mat.propertyGroup("Enu").set("nu", new String[][] {{nu}});
    }
}
