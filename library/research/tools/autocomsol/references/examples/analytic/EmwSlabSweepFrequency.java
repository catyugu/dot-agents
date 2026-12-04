import com.comsol.model.Material;
import com.comsol.model.MeshFeature;
import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Plane wave at normal incidence on a dielectric slab, swept over frequency.
 *
 * <p>A periodic unit cell (air box + centred slab, n = 2) with two periodic ports and Floquet
 * periodic conditions on the four side faces. The frequency study sweeps 2-3 GHz in 0.1 GHz steps,
 * and the exported S11dB/S21dB curve is compared with the Fabry-Perot solution at every frequency.
 *
 * <p>All faces and domains are named selections: ports by their z plane, periodic pairs by their x
 * and y planes, the slab by the geometry feature that created it. The IdenticalMesh groups reuse
 * the same side selections, which keeps the mesh pairing and the Floquet pairing from drifting
 * apart.
 */
public class EmwSlabSweepFrequency {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("period", "10[mm]", "unit cell side");
        model.param().set("t_slab", "6[mm]", "slab thickness");
        model.param().set("h_air", "15[mm]", "air layer height per side");
        model.param().set("alpha", "0[deg]", "incidence angle");
        model.param().set("n_air", "1", "air refractive index");
        model.param().set("n_slab", "2", "slab refractive index");
        model.param().set("f_min", "2.0[GHz]", "sweep start");
        model.param().set("f_max", "3.0[GHz]", "sweep end");
        model.param().set("f_step", "0.1[GHz]", "sweep step");
        model.param().set("mh", "2.5[mm]", "maximum mesh size");
        model.param().set("mh_slab", "1.25[mm]", "slab maximum mesh size");
        model.param().set("hz", "h_air+t_slab/2", "port distance from the mid-plane");

        model.component().create(comp, true);
        com.comsol.model.GeomSequence geom = model.component(comp).geom().create("geom1", 3);
        geom.create("blk_air", "Block");
        geom.feature("blk_air").set("pos", new String[] {"0", "0", "0"});
        geom.feature("blk_air").set("base", "center");
        geom.feature("blk_air").set("size", new String[] {"period", "period", "2*h_air+t_slab"});
        geom.create("blk_slab", "Block");
        geom.feature("blk_slab").set("pos", new String[] {"0", "0", "0"});
        geom.feature("blk_slab").set("base", "center");
        geom.feature("blk_slab").set("size", new String[] {"period", "period", "t_slab"});
        geom.create("uni1", "Union");
        geom.feature("uni1").selection("input").set(new String[] {"blk_air", "blk_slab"});
        geom.feature("blk_slab").set("selresult", "on");
        geom.run();

        SelectionFeature portBottom = faceAtZ(model, comp, "port_bottom", "-hz");
        SelectionFeature portTop = faceAtZ(model, comp, "port_top", "hz");
        SelectionFeature xMin = faceAtX(model, comp, "x_min", "-period/2");
        SelectionFeature xMax = faceAtX(model, comp, "x_max", "period/2");
        SelectionFeature yMin = faceAtY(model, comp, "y_min", "-period/2");
        SelectionFeature yMax = faceAtY(model, comp, "y_max", "period/2");
        SelectionFeature xPair = union(model, comp, "x_pair", "x_min", "x_max");
        SelectionFeature yPair = union(model, comp, "y_pair", "y_min", "y_max");
        System.out.println("PORT_BOTTOM " + Arrays.toString(portBottom.entities()));
        System.out.println("PORT_TOP " + Arrays.toString(portTop.entities()));
        System.out.println("X_MIN " + Arrays.toString(xMin.entities())
                + " X_MAX " + Arrays.toString(xMax.entities()));
        System.out.println("Y_MIN " + Arrays.toString(yMin.entities())
                + " Y_MAX " + Arrays.toString(yMax.entities()));
        System.out.println("SLAB_DOMAINS "
                + Arrays.toString(model.component(comp).selection("geom1_blk_slab_dom").entities()));

        SelectionFeature air = model.component(comp).selection().create("air", "Complement");
        air.set("entitydim", "3");
        air.set("input", new String[] {"geom1_blk_slab_dom"});
        System.out.println("AIR_DOMAINS " + Arrays.toString(air.entities()));

        // The mesh Size feature needs geometry + entity ids; a named selection is silently ignored
        // and applies the size to the whole model.
        SelectionFeature slabBox = model.component(comp).selection().create("slab_box", "Box");
        slabBox.set("entitydim", "3");
        slabBox.set("zmin", "-t_slab/2-1e-6[m]");
        slabBox.set("zmax", "t_slab/2+1e-6[m]");
        slabBox.set("xmin", "-period");
        slabBox.set("xmax", "period");
        slabBox.set("ymin", "-period");
        slabBox.set("ymax", "period");
        slabBox.set("condition", "inside");
        System.out.println("SLAB_BOX_DOMAINS " + Arrays.toString(slabBox.entities()));

        setIndexMaterial(model, comp, "mat_air", "Air", "air", "n_air");
        setIndexMaterial(model, comp, "mat_slab", "Slab", "geom1_blk_slab_dom", "n_slab");

        model.component(comp).physics().create("emw", "ElectromagneticWaves", "geom1");
        model.component(comp).physics("emw").feature("wee1")
                .set("DisplacementFieldModel", "RefractiveIndex");
        setPeriodicPort(model, comp, "port1", 1, "port_bottom", true);
        setPeriodicPort(model, comp, "port2", 2, "port_top", false);
        setFloquetPeriodic(model, comp, "pc1", "x_pair");
        setFloquetPeriodic(model, comp, "pc2", "y_pair");

        model.component(comp).mesh().create("mesh1");
        com.comsol.model.MeshSequence mesh = model.component(comp).mesh("mesh1");
        MeshFeature id1 = mesh.create("id1", "IdenticalMesh");
        id1.selection("group1").named("x_min");
        id1.selection("group2").named("x_max");
        MeshFeature id2 = mesh.create("id2", "IdenticalMesh");
        id2.selection("group1").named("y_min");
        id2.selection("group2").named("y_max");
        MeshFeature ftet = mesh.create("ftet1", "FreeTet");
        MeshFeature size1 = ftet.create("size1", "Size");
        size1.set("custom", "on");
        size1.set("hmax", "mh");
        size1.set("hmin", "0.2[mm]");
        size1.set("hcurve", 0.6);
        size1.set("hgrad", 1.5);
        MeshFeature size2 = ftet.create("size2", "Size");
        size2.selection().geom("geom1", 3).set(slabBox.entities());
        size2.set("custom", "on");
        size2.set("hmax", "mh_slab");
        mesh.run();

        model.study().create("std1");
        model.study("std1").create("freq", "Frequency");
        model.study("std1").feature("freq").set("plist", "range(f_min,f_step,f_max)");
        model.study("std1").feature("freq").set("punit", "GHz");
        model.study("std1").run();

        model.result().create("pg1", "PlotGroup1D");
        model.result("pg1").set("data", "dset1");
        model.result("pg1").create("glob1", "Global");
        model.result("pg1").feature("glob1").set("expr", new String[] {"emw.S11dB", "emw.S21dB"});
        model.result("pg1").feature("glob1").set("xdataexpr", "freq");
        model.result("pg1").feature("glob1").set("xdataunit", "GHz");
        model.result("pg1").run();

        String csv = args.length > 1 ? args[1] : "EmwSlabSweepFrequency.csv";
        model.result().export().create("data1", "Plot");
        model.result().export("data1").set("plotgroup", "pg1");
        model.result().export("data1").set("filename", csv);
        model.result().export("data1").run();

        model.save(args.length > 0 ? args[0] : "EmwSlabSweepFrequency.mph");
        System.out.println("EMW_SLAB_SWEEP_OK");
    }

    /** Selects the planar face at z with full containment. */
    private static SelectionFeature faceAtZ(Model model, String comp, String tag, String z) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("zmin", "(" + z + ")-1e-7[m]");
        sel.set("zmax", "(" + z + ")+1e-7[m]");
        sel.set("xmin", "-period");
        sel.set("xmax", "period");
        sel.set("ymin", "-period");
        sel.set("ymax", "period");
        sel.set("condition", "inside");
        return sel;
    }

    /** Selects the planar face at x with full containment. */
    private static SelectionFeature faceAtX(Model model, String comp, String tag, String x) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("xmin", "(" + x + ")-1e-7[m]");
        sel.set("xmax", "(" + x + ")+1e-7[m]");
        sel.set("ymin", "-period");
        sel.set("ymax", "period");
        sel.set("zmin", "-2*hz");
        sel.set("zmax", "2*hz");
        sel.set("condition", "inside");
        return sel;
    }

    /** Selects the planar face at y with full containment. */
    private static SelectionFeature faceAtY(Model model, String comp, String tag, String y) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("ymin", "(" + y + ")-1e-7[m]");
        sel.set("ymax", "(" + y + ")+1e-7[m]");
        sel.set("xmin", "-period");
        sel.set("xmax", "period");
        sel.set("zmin", "-2*hz");
        sel.set("zmax", "2*hz");
        sel.set("condition", "inside");
        return sel;
    }

    /** Unions two face selections. */
    private static SelectionFeature union(Model model, String comp, String tag, String a, String b) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Union");
        sel.set("entitydim", "2");
        sel.set("input", new String[] {a, b});
        return sel;
    }

    /** Writes a refractive-index material on a domain selection. */
    private static void setIndexMaterial(Model model, String comp, String tag, String name,
            String domainSelection, String n) {
        model.component(comp).material().create(tag, "Common");
        Material mat = model.component(comp).material(tag);
        mat.label(name);
        mat.selection().named(domainSelection);
        mat.materialModel().create("RefractiveIndex", "RefractiveIndex");
        mat.propertyGroup("RefractiveIndex")
                .set("n", new String[] {n, "0", "0", "0", n, "0", "0", "0", n});
    }

    /** Creates a periodic port bound to a named face selection. */
    private static void setPeriodicPort(Model model, String comp, String tag, int name,
            String face, boolean excite) {
        model.component(comp).physics("emw").create(tag, "Port", 2);
        model.component(comp).physics("emw").feature(tag).selection().named(face);
        model.component(comp).physics("emw").feature(tag).set("PortName", String.valueOf(name));
        model.component(comp).physics("emw").feature(tag).set("PortExcitation", excite ? "on" : "off");
        model.component(comp).physics("emw").feature(tag).set("PortType", "Periodic");
        model.component(comp).physics("emw").feature(tag)
                .set("Eampl", new String[][] {{"0"}, {"1"}, {"0"}});
        model.component(comp).physics("emw").feature(tag).set(
                "n", new String[] {"n_air", "0", "0", "0", "n_air", "0", "0", "0", "n_air"});
        model.component(comp).physics("emw").feature(tag).set("alpha1_inc", "alpha");
        model.component(comp).physics("emw").feature(tag).set("Pin", "1[W]");
    }

    /** Creates a Floquet periodic condition bound to a named face pair. */
    private static void setFloquetPeriodic(Model model, String comp, String tag, String faces) {
        model.component(comp).physics("emw").create(tag, "PeriodicCondition", 2);
        model.component(comp).physics("emw").feature(tag).selection().named(faces);
        model.component(comp).physics("emw").feature(tag).set("PeriodicType", "Floquet");
        model.component(comp).physics("emw").feature(tag)
                .set("Floquet_source", "FromPeriodicPort");
    }
}
