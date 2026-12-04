import com.comsol.model.MeshFeature;
import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Kirsch stress concentration: a 3D quarter plate with a central hole under uniaxial tension.
 *
 * <p>A W x W x t quarter plate (a/W = 0.1, t/a = 0.4) is pulled at x = W by a uniform traction and
 * held by rollers on the two symmetry planes, so the hole equator carries the analytic Kt = 3,
 * corrected to 3.03 by the finite width.
 *
 * <p>Every selection is native. A Box with {@code condition=inside} over the hole quadrant picks
 * the cylindrical wall: the wall lies entirely inside that box while every other face runs past
 * it, so the curved face needs no id and no geometry sampling.
 *
 * <p>The wall size alone decides the answer, and it is cheap because only the wall carries it.
 * Volume 20 mm plus wall 2.5 mm reaches Kt = 3.08 on 14k elements; the same model with one uniform
 * 10 mm size spends 77k elements and reads Kt = 2.34, because a 10 mm wall cannot represent the
 * rim; first-order elements on the 79k-element 8 mm mesh read Kt = 1.68, so the quadratic default
 * is what makes the coarse wall affordable.
 */
public class SmPlateHoleStationary {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";
        double a = 0.05; // hole radius
        double W = 0.5; // quarter-plate side, a/W = 0.1
        double t = 0.02; // plate thickness, t/a = 0.4
        double sigma = 1e6; // far-field tension (Pa), along +x
        double E = 200e9, nu = 0.3;
        String hVol = "0.02[m]"; // volume element size
        String hWall = "0.0025[m]"; // hole wall, a/20

        model.param().set("a", a + "[m]", "hole radius");
        model.param().set("W", W + "[m]", "quarter-plate side");
        model.param().set("t", t + "[m]", "plate thickness");
        model.param().set("sig0", sigma + "[Pa]", "far-field tension");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 3);
        // Block: x in [0,W], y in [0,W], z in [0,t]
        model.component(comp).geom("geom1").create("blk1", "Block");
        model.component(comp).geom("geom1").feature("blk1")
                .set("size", new String[] {"W", "W", "t"});
        // Cylinder: radius a, axis +z from z = 0, so the difference leaves one quarter of the hole
        model.component(comp).geom("geom1").create("cyl1", "Cylinder");
        model.component(comp).geom("geom1").feature("cyl1").set("r", "a");
        model.component(comp).geom("geom1").feature("cyl1").set("h", "t");
        model.component(comp).geom("geom1").create("diff1", "Difference");
        model.component(comp).geom("geom1").feature("diff1").selection("input")
                .set(new String[] {"blk1"});
        model.component(comp).geom("geom1").feature("diff1").selection("input2")
                .set(new String[] {"cyl1"});
        model.component(comp).geom("geom1").run();

        SelectionFeature hole = box(model, comp, "hole", 2,
                "-1e-6[m]", "a+1e-6[m]", "-1e-6[m]", "a+1e-6[m]", "-1e-6[m]", "t+1e-6[m]");
        SelectionFeature symX = box(model, comp, "sym_x", 2,
                "-1e-6[m]", "1e-6[m]", "-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "t+1e-6[m]");
        SelectionFeature symY = box(model, comp, "sym_y", 2,
                "-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "1e-6[m]", "-1e-6[m]", "t+1e-6[m]");
        SelectionFeature load = box(model, comp, "load", 2,
                "W-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "t+1e-6[m]");
        SelectionFeature solid = box(model, comp, "solid_dom", 3,
                "-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "W+1e-6[m]", "-1e-6[m]", "t+1e-6[m]");
        System.out.println("HOLE " + Arrays.toString(hole.entities()));
        System.out.println("SYM_X " + Arrays.toString(symX.entities()));
        System.out.println("SYM_Y " + Arrays.toString(symY.entities()));
        System.out.println("LOAD " + Arrays.toString(load.entities()));
        System.out.println("SOLID " + Arrays.toString(solid.entities()));

        model.component(comp).physics().create("solid", "SolidMechanics", "geom1");
        model.component(comp).physics("solid").feature("lemm1").set("E_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("E", E + "[Pa]");
        model.component(comp).physics("solid").feature("lemm1").set("nu_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("nu", nu + "");

        model.component(comp).physics("solid").create("sym_x", "Roller", 2);
        model.component(comp).physics("solid").feature("sym_x").selection().named("sym_x");
        model.component(comp).physics("solid").create("sym_y", "Roller", 2);
        model.component(comp).physics("solid").feature("sym_y").selection().named("sym_y");
        model.component(comp).physics("solid").create("bl1", "BoundaryLoad", 2);
        model.component(comp).physics("solid").feature("bl1").selection().named("load");
        model.component(comp).physics("solid").feature("bl1").set("LoadType", "ForceArea");
        model.component(comp).physics("solid").feature("bl1")
                .set("FperArea", new String[] {"sig0", "0", "0"});
        // The two symmetry rollers hold x/y translation and both rotations; suppression removes the
        // remaining z translation.
        model.component(comp).physics("solid").create("rms1", "RigidMotionSuppression", 3);
        model.component(comp).physics("solid").feature("rms1").selection().named("solid_dom");

        model.component(comp).mesh().create("mesh1");
        MeshFeature ftet = model.component(comp).mesh("mesh1").create("ftet1", "FreeTet");
        MeshFeature volume = ftet.create("size_glob", "Size");
        volume.set("custom", "on");
        volume.set("hmax", hVol);
        volume.set("hmin", "0.001[m]");
        volume.set("hgrad", 1.4);
        MeshFeature wall = ftet.create("size_wall", "Size");
        wall.selection().named("hole");
        wall.set("custom", "on");
        wall.set("hmax", hWall);
        model.component(comp).mesh("mesh1").run();
        System.out.println("MESH_ELEMS " + model.component(comp).mesh("mesh1").getNumElem());

        model.study().create("std1");
        model.study("std1").create("stat", "Stationary");
        model.study("std1").run();
        System.out.println("SMPLATEHOLE_SOLVE_OK");

        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        String csvOut = args.length > 1 ? args[1] : "SmPlateHoleStationary.csv";
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1")
                .set("expr", new String[] {"solid.sx", "solid.sy", "solid.sxy", "solid.mises"});
        model.result().export("data1").run();
        String outPath = args.length > 0 ? args[0] : "SmPlateHoleStationary.mph";
        model.save(outPath);
        System.out.println("SMPLATEHOLE_OK");
    }

    /** A Box selection in the given entity dimension, bound by full containment. */
    private static SelectionFeature box(Model model, String comp, String tag, int dim,
                                        String xmin, String xmax, String ymin, String ymax,
                                        String zmin, String zmax) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", String.valueOf(dim));
        sel.set("xmin", xmin);
        sel.set("xmax", xmax);
        sel.set("ymin", ymin);
        sel.set("ymax", ymax);
        sel.set("zmin", zmin);
        sel.set("zmax", zmax);
        sel.set("condition", "inside");
        return sel;
    }
}
