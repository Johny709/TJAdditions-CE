package tj.capability.impl.workable;

import codechicken.lib.raytracer.CuboidRayTraceResult;
import gregicadditions.GAValues;
import gregtech.api.block.machines.BlockMachine;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.pipenet.block.material.TileEntityMaterialPipeBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.FluidStack;
import tj.capability.IMachineHandler;
import tj.capability.LinkEvent;
import tj.capability.AbstractWorkableHandler;
import tj.machines.AcceleratorBlacklist;
import tj.machines.singleblock.MetaTileEntityAcceleratorAnchorPoint;

import javax.annotation.Nonnull;
import java.util.Arrays;
import java.util.Objects;

import static gregtech.api.unification.material.Materials.UUMatter;
import static tj.capability.impl.workable.AcceleratorWorkableHandler.AcceleratorMode.*;

public class AcceleratorWorkableHandler extends AbstractWorkableHandler<IMachineHandler> {

    private final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
    private AcceleratorMode acceleratorMode = AcceleratorMode.RANDOM_TICK;
    private long energyPerTickCached;
    private int gtAcceleratorTier;
    private int energyMultiplier = 1;
    private int fluidConsumption;
    private int area;
    @Nonnull
    private String[] entityLinkName = new String[0];
    @Nonnull
    private BlockPos[] entityLinkBlockPos = new BlockPos[0];
    private NBTTagCompound linkData;

    public AcceleratorWorkableHandler(MetaTileEntity metaTileEntity) {
        super(metaTileEntity);
        this.maxProgress = 1;
        this.isWorking = false;
    }

    @Override
    public void initialize(int busCount) {
        super.initialize(busCount);
        this.area = (this.handler.getTier() * 2) + 1;
        this.gtAcceleratorTier = this.handler.getTier() - GAValues.UHV;
        this.fluidConsumption = (int) Math.pow(4, this.gtAcceleratorTier - 1) * 1000;
        if (this.acceleratorMode != AcceleratorMode.GT_TILE_ENTITY) {
            this.entityLinkName = Arrays.copyOf(this.entityLinkName, this.handler.getTier());
            this.entityLinkBlockPos = Arrays.copyOf(this.entityLinkBlockPos, this.handler.getTier());
        }
        this.setLinkedEntitiesPos(this.metaTileEntity);
        this.updateEnergyPerTick();
        if (this.linkData != null) {
            int size = this.linkData.getInteger("Size") - this.entityLinkBlockPos.length;
            int remaining = Math.max(0, (this.linkData.getInteger("I") - size));
            this.linkData.setInteger("Size", this.entityLinkBlockPos.length);
            this.linkData.setInteger("I", remaining);
        }
    }

    @Override
    protected boolean startRecipe() {
        this.energyPerTick = this.energyPerTickCached;
        return true;
    }

    @Override
    protected boolean completeRecipe() {
        final WorldServer world = (WorldServer) this.metaTileEntity.getWorld();
        switch (this.acceleratorMode) {
            case TILE_ENTITY:
                for (BlockPos pos : this.entityLinkBlockPos) {
                    if (pos == null) continue;
                    final TileEntity targetTE = world.getTileEntity(pos);
                    if (targetTE == null || targetTE instanceof TileEntityMaterialPipeBase || targetTE instanceof MetaTileEntityHolder) continue;
                    boolean horror = false;
                    if (clazz != null && targetTE instanceof ITickable) {
                        horror = clazz.isInstance(targetTE);
                    }
                    if (targetTE instanceof ITickable && (!horror || !world.isRemote)) {
                        final int size = (int) Math.pow(2, this.handler.getTier());
                        for (int i = 0; i < size; i++) {
                            ((ITickable) targetTE).update();
                        }
                    }
                }
                break;

            case GT_TILE_ENTITY:
                if (this.gtAcceleratorTier < 1 || this.entityLinkBlockPos[0] == null) break;
                final FluidStack uuMatter = UUMatter.getFluid(this.fluidConsumption);
                if (uuMatter.isFluidStackIdentical(this.handler.getImportFluidTank().drain(uuMatter, false))) {
                    this.handler.getImportFluidTank().drain(uuMatter, true);
                    final MetaTileEntity targetGTTE = BlockMachine.getMetaTileEntity(world, this.entityLinkBlockPos[0]);
                    if (targetGTTE == null || targetGTTE instanceof AcceleratorBlacklist) break;
                    final int size = (int) Math.pow(4, this.gtAcceleratorTier);
                    for (int i = 0; i < size; i++) {
                        targetGTTE.update();
                    }
                }
                break;

            case RANDOM_TICK:
                for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
                    final BlockPos blockPos = this.entityLinkBlockPos[i];
                    if (blockPos == null) continue;
                    final MetaTileEntity targetGTTE = BlockMachine.getMetaTileEntity(world, blockPos);
                    if (targetGTTE instanceof MetaTileEntityAcceleratorAnchorPoint) {
                        if (((MetaTileEntityAcceleratorAnchorPoint) targetGTTE).isRedStonePowered()) continue;
                    }
                    this.cell.setPos(blockPos.getX() - this.handler.getTier(), blockPos.getY() - this.handler.getTier(), blockPos.getZ());
                    for (int x = 0; x < this.area; x++) {
                        for (int y = 0; y < this.area; y++) {
                            IBlockState targetBlock = world.getBlockState(this.cell.setPos(this.cell.getX() + x, this.cell.getY() + y, this.cell.getZ()));
                            if (!targetBlock.getBlock().getTickRandomly()) continue;
                            final int size = (int) Math.pow(2, this.handler.getTier());
                            for (int j = 0; j < size; j++) {
                                if (world.rand.nextInt(100) == 0) {
                                    targetBlock.getBlock().randomTick(world, this.cell, targetBlock, world.rand);
                                }
                            }
                        }
                    }
                }
        }
        return true;
    }

    static Class clazz;

    static {
        try {
            clazz = Class.forName("cofh.core.block.TileCore");
        } catch (Exception ignored) {

        }
    }

    public boolean onScrewDriverClick(EntityPlayer playerIn, EnumHand hand, EnumFacing facing, CuboidRayTraceResult hitResult) {
        switch (this.acceleratorMode) {
            case RANDOM_TICK:
                this.acceleratorMode = TILE_ENTITY;
                this.energyMultiplier = 1;
                this.reinitializeEntityLinks(this.handler.getTier());
                break;
            case TILE_ENTITY:
                this.acceleratorMode = GT_TILE_ENTITY;
                this.energyMultiplier = 64;
                this.reinitializeEntityLinks(1);
                break;
            case GT_TILE_ENTITY:
                this.acceleratorMode = RANDOM_TICK;
                this.energyMultiplier = 1;
                this.reinitializeEntityLinks(this.handler.getTier());
        }
        this.updateEnergyPerTick();
        if (this.linkData != null) {
            this.linkData.setInteger("Size", this.entityLinkBlockPos.length);
            this.linkData.setInteger("I", this.entityLinkBlockPos.length);
        }
        if (!this.metaTileEntity.getWorld().isRemote)
            playerIn.sendStatusMessage(new TextComponentTranslation(this.acceleratorMode.getName()), false);
        return true;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        final NBTTagCompound compound = super.serializeNBT();
        final NBTTagList linkList = new NBTTagList();
        for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
            if (this.entityLinkBlockPos[i] != null) {
                final NBTTagCompound tag = new NBTTagCompound();
                tag.setInteger("index", i);
                tag.setDouble("x", this.entityLinkBlockPos[i].getX());
                tag.setDouble("y", this.entityLinkBlockPos[i].getY());
                tag.setDouble("z", this.entityLinkBlockPos[i].getZ());
                tag.setString("name", this.entityLinkName[i]);
                linkList.appendTag(tag);
            }
        }
        compound.setTag("links", linkList);
        compound.setInteger("energyMultiplier", this.energyMultiplier);
        compound.setInteger("acceleratorMode", this.acceleratorMode.ordinal());
        compound.setInteger("blockPosSize", this.entityLinkBlockPos.length);
        if (this.linkData != null)
            compound.setTag("link.XYZ", this.linkData);
        return compound;
    }

    @Override
    public void deserializeNBT(NBTTagCompound compound) {
        super.deserializeNBT(compound);
        this.energyMultiplier = compound.getInteger("energyMultiplier");
        this.acceleratorMode = AcceleratorMode.values()[compound.getInteger("acceleratorMode")];
        this.entityLinkName = new String[compound.getInteger("blockPosSize")];
        this.entityLinkBlockPos = new BlockPos[compound.getInteger("blockPosSize")];
        final NBTTagList linkList = compound.getTagList("links", Constants.NBT.TAG_COMPOUND);
        for (NBTBase nbtBase : linkList) {
            final NBTTagCompound tag = (NBTTagCompound) nbtBase;
            int i = tag.getInteger("index");
            this.entityLinkBlockPos[i] = new BlockPos(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            this.entityLinkName[i] = tag.getString("name");
        }
        if (compound.hasKey("link.XYZ"))
            this.linkData = compound.getCompoundTag("link.XYZ");
    }

    @Override
    public void receiveCustomData(int id, PacketBuffer buffer) {
        super.receiveCustomData(id, buffer);
        switch (id) {
            case 4:
                final int index = buffer.readInt();
                final String name = buffer.readString(Short.MAX_VALUE);
                final BlockPos pos = buffer.readBlockPos();
                this.setPosition(index, name, pos);
                break;
            case 5:
                this.removePositon(buffer.readInt());
                break;
            case 6:
                this.reinitializeEntityLinks(buffer.readInt());
                break;
            case 7:
                this.setReset(true);
                break;
        }
    }

    @Override
    public void writeInitialData(PacketBuffer buffer) {
        super.writeInitialData(buffer);
        buffer.writeInt(this.entityLinkName.length);
        for (String name : this.entityLinkName) {
            buffer.writeBoolean(name != null);
            if (name != null)
                buffer.writeString(name);
        }
        buffer.writeInt(this.entityLinkBlockPos.length);
        for (BlockPos pos : this.entityLinkBlockPos) {
            buffer.writeBoolean(pos != null);
            if (pos != null)
                buffer.writeBlockPos(pos);
        }
    }

    @Override
    public void receiveInitialData(PacketBuffer buffer) {
        super.receiveInitialData(buffer);
        this.entityLinkName = new String[buffer.readInt()];
        for (int i = 0; i < this.entityLinkName.length; i++) {
            if (buffer.readBoolean())
                this.entityLinkName[i] = buffer.readString(Short.MAX_VALUE);
        }
        this.entityLinkBlockPos = new BlockPos[buffer.readInt()];
        for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
            if (buffer.readBoolean())
                this.entityLinkBlockPos[i] = buffer.readBlockPos();
        }
    }

    public void renameLink(String name, String id) {
        int index = id.lastIndexOf(":");
        index = Integer.parseInt(id.substring(index + 1));
        this.setPosition(index, name, this.entityLinkBlockPos[index]);
    }

    private void updateEnergyPerTick() {
        final long count = Arrays.stream(this.entityLinkBlockPos).filter(Objects::nonNull).count();
        this.energyPerTickCached = (long) Math.max(1, (((Math.pow(4, this.handler.getTier()) * 8) * this.energyMultiplier) * count) / this.maxProgress);
        this.energyPerTick = this.energyPerTickCached;
        this.metaTileEntity.markDirty();
    }

    public void setPosition(int index, String name, BlockPos pos) {
        this.entityLinkName[index] = name;
        this.entityLinkBlockPos[index] = pos;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(4, buffer -> {
                buffer.writeInt(index);
                buffer.writeString(name);
                buffer.writeBlockPos(pos);
            });
            this.updateEnergyPerTick();
        }
    }

    public void removePositon(int index) {
        this.entityLinkName[index] = null;
        this.entityLinkBlockPos[index] = null;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(5, buffer -> buffer.writeInt(index));
            this.updateEnergyPerTick();
        }
    }

    private void reinitializeEntityLinks(int size) {
        this.entityLinkName = new String[size];
        this.entityLinkBlockPos = new BlockPos[size];
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(6, buffer -> buffer.writeInt(size));
            this.updateEnergyPerTick();
        }
    }

    public void setReset(boolean reset) {
        Arrays.fill(this.entityLinkName, null);
        Arrays.fill(this.entityLinkBlockPos, null);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(7, buffer -> {});
            this.linkData.setInteger("I", this.entityLinkBlockPos.length);
            this.updateEnergyPerTick();
        }
    }

    public void setLinkedEntitiesPos(MetaTileEntity metaTileEntity) {
        Arrays.stream(this.entityLinkBlockPos)
                .filter(Objects::nonNull)
                .map(blockPos -> BlockMachine.getMetaTileEntity(this.metaTileEntity.getWorld(), blockPos))
                .filter(entity -> entity instanceof LinkEvent)
                .forEach(entity -> ((LinkEvent) entity).onLink(metaTileEntity));
    }

    public int getFluidConsumption() {
        return this.fluidConsumption;
    }

    public BlockPos[] getEntityLinkBlockPos() {
        return this.entityLinkBlockPos;
    }

    public String[] getEntityLinkName() {
        return this.entityLinkName;
    }

    public NBTTagCompound getLinkData() {
        return this.linkData;
    }

    public void setLinkData(NBTTagCompound linkData) {
        this.linkData = linkData;
        this.metaTileEntity.markDirty();
    }

    public AcceleratorMode getAcceleratorMode() {
        return this.acceleratorMode;
    }

    @Override
    public void setMaxProgress(int maxProgress) {
        super.setMaxProgress(maxProgress);
        this.updateEnergyPerTick();
    }

    public enum AcceleratorMode implements IStringSerializable {
        RANDOM_TICK("gregtech.machine.world_accelerator.mode.entity"),
        TILE_ENTITY("gregtech.machine.world_accelerator.mode.tile"),
        GT_TILE_ENTITY("tj.multiblock.large_world_accelerator.mode.GT");

        private final String locale;

        AcceleratorMode(String locale) {
            this.locale = locale;
        }

        @Nonnull
        @Override
        public String getName() {
            return this.locale;
        }
    }
}
