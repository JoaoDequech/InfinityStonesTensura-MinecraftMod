package com.infinitystones.tensura.compat.create.ponder;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateBlocks;
import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
import com.infinitystones.tensura.compat.create.space.VoidCondenserBlockEntity;
import com.infinitystones.tensura.registry.ModItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Ponder scenes of the Space line (client only, added from CreateRegistrar). Texts live in en_us under infinity.ponder.*. */
public class SpacePonder implements PonderPlugin {
    @Override public String getModId() { return InfinityStones.MOD_ID; }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(CreateBlocks.VOID_CONDENSER.getId(), "space/void_condenser", SpacePonder::condenser);
        helper.addStoryBoard(CreateBlocks.FOLD_CONTROLLER.getId(), "space/fold_ring", SpacePonder::foldRing);
        helper.addStoryBoard(CreateBlocks.FOLD_CASING.getId(), "space/fold_ring", SpacePonder::foldRing);
        helper.addStoryBoard(CreateBlocks.STONE_SOCKET.getId(), "space/stone_socket", SpacePonder::socket);
        helper.addStoryBoard(CreateBlocks.VOID_CONDENSER.getId(), "space/dust_pipe", SpacePonder::dustPipe);
        helper.addStoryBoard(CreateBlocks.FOLD_CONTROLLER.getId(), "space/dust_pipe", SpacePonder::dustPipe);
        helper.addStoryBoard(CreateBlocks.FOLD_PORT.getId(), "space/fold_port", SpacePonder::port);
    }

    private static CompoundTag spaceStone() {
        CompoundTag t = new CompoundTag();
        t.putString("id", ModItems.SPACE_STONE.getId().toString());
        t.putInt("count", 1);
        return t;
    }

    static void condenser(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("void_condenser", "Condensing Void Dust");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos motor = util.grid().at(2, 1, 2), cond = util.grid().at(2, 2, 2), sock = util.grid().at(4, 1, 2);
        Selection condSel = util.select().position(cond);
        scene.idle(10);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(condSel, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60).text("The Void Condenser presses Eyes of Ender and Space Residue into Void Dust")
                .pointAt(util.vector().topOf(cond)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.world().setKineticSpeed(util.select().position(motor).add(condSel), 64);
        scene.effects().rotationSpeedIndicator(motor);
        scene.overlay().showText(60).text("It needs at least " + VoidCondenserBlockEntity.MIN_RPM + " RPM from a shaft below")
                .pointAt(util.vector().blockSurface(cond, Direction.DOWN)).placeNearTarget().colored(PonderPalette.INPUT).attachKeyFrame();
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(cond), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.ENDER_EYE));
        scene.overlay().showText(70).text("Insert by hand or with funnels and hoppers: an Eye gives " + VoidCondenserBlockEntity.EYE_YIELD
                        + " dust, a Space Residue gives " + VoidCondenserBlockEntity.RESIDUE_YIELD)
                .pointAt(util.vector().topOf(cond)).placeNearTarget().attachKeyFrame();
        for (int i = 1; i <= 6; i++) {
            int out = i * 8;
            scene.world().modifyBlockEntityNBT(condSel, VoidCondenserBlockEntity.class, n -> n.putInt("Output", out));
            scene.idle(12);
        }
        scene.overlay().showText(70).text("The dial and the glowing chamber show how much dust is stored. Take it out by hand or pull it with a funnel")
                .pointAt(util.vector().blockSurface(cond, Direction.NORTH)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(80);
        scene.world().setKineticSpeed(util.select().position(motor).add(condSel), 0);
        scene.world().showSection(util.select().position(sock), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(sock), StoneSocketBlockEntity.class, n -> n.put("Stone", spaceStone()));
        scene.world().modifyBlockEntityNBT(condSel, VoidCondenserBlockEntity.class, n -> n.putBoolean("Socket", true));
        scene.overlay().showText(70).text("A Space Stone seated in a Stone Socket nearby runs it without any rotation")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void dustPipe(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("dust_pipe", "Piping Void Dust");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        BlockPos cond = util.grid().at(1, 2, 2), pump = util.grid().at(2, 2, 2), tank = util.grid().at(4, 2, 2), ctrl = util.grid().at(6, 2, 2);
        Selection drive = util.select().fromTo(2, 2, 3, 3, 2, 3).add(util.select().position(pump));
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 2, 2), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(cond), VoidCondenserBlockEntity.class, n -> n.putInt("Output", 64));
        scene.idle(15);
        scene.overlay().showText(70).text("Void Dust also flows like a fluid: one dust is 100 mB")
                .pointAt(util.vector().topOf(cond)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().fromTo(2, 2, 2, 3, 2, 3), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(drive, 64);
        scene.effects().rotationSpeedIndicator(util.grid().at(3, 2, 3));
        scene.overlay().showText(70).text("A Mechanical Pump draws the dust out of the Condenser into pipes")
                .pointAt(util.vector().centerOf(pump)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().position(tank), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70).text("Glass pipes and Fluid Tanks show the drifting grains as they pass")
                .pointAt(util.vector().centerOf(tank)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().fromTo(5, 2, 2, 6, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80).text("A Fold Controller takes piped dust straight into its reservoir to pay for crossings")
                .pointAt(util.vector().topOf(ctrl)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    static void port(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("fold_port", "Sending items through a Fold Ring");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos port = util.grid().at(2, 2, 2);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 3, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(port), Direction.WEST);
        scene.idle(10);
        scene.overlay().showText(70).text("Attach a Fold Port to the outside of a formed Fold Ring")
                .pointAt(util.vector().blockSurface(port, Direction.EAST)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().fromTo(2, 3, 2, 2, 4, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80).text("Funnels, hoppers or chutes feed it: while the portal is open, items fly through it to the paired ring's port")
                .pointAt(util.vector().topOf(port)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(80).text("The ring's filter and dust toll apply; items the filter refuses stay in the funnel instead of clogging the port")
                .pointAt(util.vector().centerOf(port)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(70).text("At the other ring, pull the arrivals out of its port with a hopper or funnel. Throwing items into the portal still works too")
                .pointAt(util.vector().centerOf(port)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void foldRing(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("fold_ring", "Building a Fold Ring");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.scaleSceneView(0.65f);
        scene.setSceneOffsetY(-1.5f);
        BlockPos motor = util.grid().at(3, 1, 3), ctrl = util.grid().at(3, 2, 3);
        Selection ctrlSel = util.select().position(ctrl);
        scene.idle(10);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(ctrlSel, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60).text("The Fold Controller opens a gate to another controller, even in another dimension")
                .pointAt(util.vector().topOf(ctrl)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        for (int y = 2; y <= 6; y++) {
            scene.world().showSection(util.select().fromTo(1, y, 3, 5, y, 3).substract(ctrlSel), Direction.DOWN);
            scene.idle(5);
        }
        scene.overlay().showText(70).text("Build an upright square ring (5x5 up to 15x15) of Fold Casing around it, the controller in the middle of the bottom edge. The inside must stay open")
                .pointAt(util.vector().centerOf(util.grid().at(3, 4, 3))).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(80);
        scene.world().setKineticSpeed(util.select().position(motor).add(ctrlSel), 32);
        scene.effects().rotationSpeedIndicator(motor);
        scene.overlay().showText(60).text("Power it with rotation from below, or with a seated Space Stone nearby")
                .pointAt(util.vector().blockSurface(ctrl, Direction.DOWN)).placeNearTarget().colored(PonderPalette.INPUT).attachKeyFrame();
        scene.idle(70);
        scene.overlay().showControls(util.vector().blockSurface(ctrl, Direction.NORTH), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(CreateItems.VOID_DUST.get()));
        scene.overlay().showText(60).text("Each crossing costs Void Dust: right-click to fill it, or feed it with funnels")
                .pointAt(util.vector().blockSurface(ctrl, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.overlay().showControls(util.vector().blockSurface(ctrl, Direction.NORTH), Pointing.DOWN, 50).rightClick().withItem(new ItemStack(CreateItems.FOLD_CARD.get()));
        scene.overlay().showText(70).text("To link, right-click this controller with a Fold Card, then right-click the other one")
                .pointAt(util.vector().blockSurface(ctrl, Direction.NORTH)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        Vec3 front = util.vector().of(3.5, 2.875, 3 - 0.02);
        scene.overlay().showFilterSlotInput(front, Direction.NORTH, 60);
        scene.overlay().showText(60).text("The front slot filters what may cross, and how many items at a time")
                .pointAt(front).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.overlay().showText(60).text("The slot on the back picks who may cross: everything, items only, no players or players only")
                .pointAt(util.vector().of(3.5, 2.875, 4.02)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.markAsFinished();
    }

    static void socket(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("stone_socket", "The Stone Socket");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos sock = util.grid().at(1, 1, 2), cond = util.grid().at(3, 1, 2);
        scene.idle(10);
        scene.world().showSection(util.select().position(sock), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(sock), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(ModItems.SPACE_STONE.get()));
        scene.world().modifyBlockEntityNBT(util.select().position(sock), StoneSocketBlockEntity.class, n -> n.put("Stone", spaceStone()));
        scene.overlay().showText(70).text("Seat an Infinity Stone in the Stone Socket: the claws close and the stone powers its line")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().position(cond), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(cond), VoidCondenserBlockEntity.class, n -> { n.putBoolean("Socket", true); n.putInt("Output", 24); });
        scene.overlay().showText(70).text("Machines of that stone's line within " + com.infinitystones.tensura.compat.create.space.SocketIndex.RANGE
                        + " blocks run without rotation")
                .pointAt(util.vector().topOf(cond)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.overlay().showText(60).text("Only the player who seated the stone can take it back")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(70);
        scene.markAsFinished();
    }
}
