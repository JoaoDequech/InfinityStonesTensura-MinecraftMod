package com.infinitystones.tensura.compat.create.ponder;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.compat.create.CreateBlocks;
import com.infinitystones.tensura.compat.create.CreateItems;
import com.infinitystones.tensura.compat.create.reality.AetherDistillerBlockEntity;
import com.infinitystones.tensura.compat.create.reality.RealityFanBlockEntity;
import com.infinitystones.tensura.compat.create.reality.UncrafterBlockEntity;
import com.infinitystones.tensura.compat.create.space.DustMakerBlockEntity;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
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

/** Ponder scenes of the Reality line (client only, added from CreateRegistrar). Texts live in en_us under infinity.ponder.*. */
public class RealityPonder implements PonderPlugin {
    @Override public String getModId() { return InfinityStones.MOD_ID; }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(CreateBlocks.AETHER_DISTILLER.getId(), "reality/aether_distiller", RealityPonder::distiller);
        helper.addStoryBoard(CreateBlocks.REALITY_FAN.getId(), "reality/reality_fan", RealityPonder::fan);
        helper.addStoryBoard(CreateBlocks.UNCRAFTER.getId(), "reality/uncrafter", RealityPonder::uncrafter);
    }

    private static CompoundTag stack(ResourceLocation id) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id.toString());
        t.putInt("count", 1);
        return t;
    }

    private static CompoundTag realityStone() { return stack(ModItems.REALITY_STONE.getId()); }

    static void distiller(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("aether_distiller", "Distilling Aether Dust");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos motor = util.grid().at(2, 1, 2), still = util.grid().at(2, 2, 2), sock = util.grid().at(4, 1, 2);
        Selection sel = util.select().position(still);
        scene.idle(10);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(sel, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60).text("The Aether Distiller boils redstone and Reality Residue into crimson Aether Dust")
                .pointAt(util.vector().topOf(still)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.world().setKineticSpeed(util.select().position(motor).add(sel), 64);
        scene.effects().rotationSpeedIndicator(motor);
        scene.overlay().showText(60).text("It needs at least " + DustMakerBlockEntity.MIN_RPM + " RPM from a shaft below")
                .pointAt(util.vector().blockSurface(still, Direction.DOWN)).placeNearTarget().colored(PonderPalette.INPUT).attachKeyFrame();
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(still), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.REDSTONE));
        scene.overlay().showText(80).text("Insert by hand or with funnels: redstone gives " + AetherDistillerBlockEntity.REDSTONE_YIELD
                        + " dust, a block of redstone " + AetherDistillerBlockEntity.BLOCK_YIELD + ", a Reality Residue " + AetherDistillerBlockEntity.RESIDUE_YIELD)
                .pointAt(util.vector().topOf(still)).placeNearTarget().attachKeyFrame();
        scene.world().modifyBlockEntityNBT(sel, AetherDistillerBlockEntity.class, n -> n.putBoolean("Running", true));
        for (int i = 1; i <= 6; i++) {
            int out = i * 8;
            scene.world().modifyBlockEntityNBT(sel, AetherDistillerBlockEntity.class, n -> n.putInt("Output", out));
            scene.idle(14);
        }
        scene.overlay().showText(70).text("The crimson haze rises with the stock. Take the dust by hand, pull it with a funnel, or pump it as a fluid")
                .pointAt(util.vector().blockSurface(still, Direction.NORTH)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(80);
        scene.world().setKineticSpeed(util.select().position(motor).add(sel), 0);
        scene.world().showSection(util.select().position(sock), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(sock), StoneSocketBlockEntity.class, n -> n.put("Stone", realityStone()));
        scene.world().modifyBlockEntityNBT(sel, AetherDistillerBlockEntity.class, n -> n.putBoolean("Socket", true));
        scene.overlay().showText(70).text("A Reality Stone seated in a Stone Socket nearby runs it without any rotation")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    static void fan(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("reality_fan", "Rewriting the air");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos motor = util.grid().at(0, 1, 2), fan = util.grid().at(1, 1, 2), d1 = util.grid().at(3, 1, 2), d2 = util.grid().at(4, 1, 2),
                sock = util.grid().at(1, 1, 4);
        Selection fanSel = util.select().position(fan), drive = util.select().position(motor).add(fanSel);
        scene.idle(10);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.world().showSection(fanSel, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(d1).add(util.select().position(d2)), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(drive, 64);
        scene.overlay().showText(70).text("The Reality Fan is a Create fan that can carry any fan processing, with nothing placed in front of it")
                .pointAt(util.vector().topOf(fan)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(fan), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(CreateItems.AETHER_DUST.get()));
        scene.world().modifyBlockEntityNBT(fanSel, RealityFanBlockEntity.class, n -> n.putInt("Aether", 32));
        scene.overlay().showText(70).text("Rewriting the air burns Aether Dust over time. Feed it by hand, with funnels, or pump it in")
                .pointAt(util.vector().topOf(fan)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(fan), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.LAVA_BUCKET));
        scene.world().modifyBlockEntityNBT(fanSel, RealityFanBlockEntity.class, n -> n.put("Catalyst", stack(ResourceLocation.withDefaultNamespace("lava_bucket"))));
        scene.world().createItemOnBeltLike(d1, Direction.UP, new ItemStack(Items.RAW_IRON));
        scene.world().createItemOnBeltLike(d2, Direction.UP, new ItemStack(Items.RAW_GOLD));
        scene.overlay().showText(80).text("Right-click a catalyst in: lava for blasting, a campfire for smoking, water for washing, a soul campfire for haunting")
                .pointAt(util.vector().topOf(fan)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        scene.world().removeItemsFromBelt(d1);
        scene.world().removeItemsFromBelt(d2);
        scene.world().createItemOnBeltLike(d1, Direction.UP, new ItemStack(Items.IRON_INGOT));
        scene.world().createItemOnBeltLike(d2, Direction.UP, new ItemStack(Items.GOLD_INGOT));
        scene.idle(30);
        scene.overlay().showControls(util.vector().blockSurface(fan, Direction.NORTH), Pointing.RIGHT, 50).rightClick().withItem(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "wrench"))));
        scene.overlay().showText(80).text("Or pick the processing with a wrench on the side panel: every fan type of Create and its add-ons is on the list")
                .pointAt(util.vector().blockSurface(fan, Direction.NORTH)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().position(sock), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(sock), StoneSocketBlockEntity.class, n -> n.put("Stone", realityStone()));
        scene.world().modifyBlockEntityNBT(fanSel, RealityFanBlockEntity.class, n -> n.putBoolean("Socket", true));
        scene.overlay().showText(70).text("With a Reality Stone seated nearby it never needs Aether. Out of Aether, it is a plain fan again")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    private static CompoundTag slot(String id, int slot) {
        CompoundTag t = stack(ResourceLocation.withDefaultNamespace(id));
        t.putByte("Slot", (byte) slot);
        return t;
    }

    static void uncrafter(SceneBuilder b, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(b);
        scene.title("uncrafter", "Taking things apart");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        BlockPos motor = util.grid().at(2, 1, 2), unc = util.grid().at(2, 2, 2), sock = util.grid().at(4, 1, 2);
        Selection sel = util.select().position(unc), drive = util.select().position(motor).add(sel);
        scene.idle(10);
        scene.world().showSection(util.select().position(motor), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(sel, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).text("The Uncrafter runs a crafting recipe backwards: an item goes in, its ingredients come out")
                .pointAt(util.vector().topOf(unc)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().setKineticSpeed(drive, 64);
        scene.effects().rotationSpeedIndicator(motor);
        scene.overlay().showText(70).text("It needs " + UncrafterBlockEntity.MIN_RPM + " RPM from below and burns " + UncrafterBlockEntity.AETHER_COST + " Aether Dust per item")
                .pointAt(util.vector().blockSurface(unc, Direction.DOWN)).placeNearTarget().colored(PonderPalette.INPUT).attachKeyFrame();
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(unc), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.PISTON));
        scene.world().modifyBlockEntityNBT(sel, UncrafterBlockEntity.class, n -> {
            n.put("Job", stack(ResourceLocation.withDefaultNamespace("piston")));
            net.minecraft.nbt.ListTag plan = new net.minecraft.nbt.ListTag();
            String[] grid = {"oak_planks", "oak_planks", "oak_planks", "cobblestone", "iron_ingot", "cobblestone", "cobblestone", "redstone", "cobblestone"};
            for (int i = 0; i < 9; i++) plan.add(slot(grid[i], i));
            n.put("Plan", plan);
            n.putInt("Progress", 0);
            n.putInt("Aether", 16);
        });
        scene.overlay().showText(90).text("The item spins up, breaks in a crimson flash, and its ingredients unravel into a ghost crafting grid, each in its recipe place")
                .pointAt(util.vector().topOf(unc).add(0, 0.3, 0)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(110);
        scene.world().modifyBlockEntityNBT(sel, UncrafterBlockEntity.class, n -> { n.remove("Job"); n.put("Plan", new net.minecraft.nbt.ListTag()); n.putInt("Progress", 0); });
        scene.overlay().showText(90).text("It always takes the whole output of the recipe (4 planks give 1 log), and refuses damaged, enchanted, named or filled items")
                .pointAt(util.vector().topOf(unc)).placeNearTarget().colored(PonderPalette.OUTPUT).attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(70).text("Take the parts by hand, or pull them out with funnels. Sneak with an empty hand to take the item back")
                .pointAt(util.vector().blockSurface(unc, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().setKineticSpeed(drive, 0);
        scene.world().showSection(util.select().position(sock), Direction.DOWN);
        scene.world().modifyBlockEntityNBT(util.select().position(sock), StoneSocketBlockEntity.class, n -> n.put("Stone", realityStone()));
        scene.world().modifyBlockEntityNBT(sel, UncrafterBlockEntity.class, n -> n.putBoolean("Socket", true));
        scene.overlay().showText(70).text("A Reality Stone seated nearby runs it with no rotation and no Aether")
                .pointAt(util.vector().topOf(sock)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }
}
