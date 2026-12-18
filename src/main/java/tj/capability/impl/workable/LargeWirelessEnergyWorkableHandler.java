package tj.capability.impl.workable;

import gregtech.api.block.machines.BlockMachine;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.metatileentity.MetaTileEntity;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import tj.capability.AbstractWorkableHandler;
import tj.capability.IMachineHandler;

import javax.annotation.Nonnull;
import java.util.Arrays;

import static gregtech.api.capability.GregtechCapabilities.CAPABILITY_ENERGY_CONTAINER;
import static gregtech.api.unification.material.Materials.Nitrogen;
import static net.minecraftforge.energy.CapabilityEnergy.ENERGY;

public class LargeWirelessEnergyWorkableHandler extends AbstractWorkableHandler<IMachineHandler> {

    @Nonnull
    private String[] entityLinkName = new String[0];
    @Nonnull
    private BlockPos[] entityLinkBlockPos = new BlockPos[0];
    @Nonnull
    private int[] entityLinkWorld = new int[0];
    @Nonnull
    private int[] entityEnergyAmps = new int[0];
    private int linkedWorldsCount;
    private int fluidConsumption;
    private long energyPerTickCached;
    private byte mode;
    private NBTTagCompound linkData;

    public LargeWirelessEnergyWorkableHandler(MetaTileEntity metaTileEntity) {
        super(metaTileEntity);
        this.maxProgress = 1;
    }

    @Override
    public void initialize(int mode) {
        super.initialize(mode);
        this.mode = (byte) mode;
        this.reinitializePosition(this.handler.getTier() * 2);
        if (this.linkData != null) {
            final int size = this.linkData.getInteger("Size") - this.entityLinkBlockPos.length;
            final int remaining = Math.max(0, (this.linkData.getInteger("I") - size));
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
    protected void progressRecipe(int progress) {
        this.progress++;
    }

    @Override
    protected boolean completeRecipe() {
        for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
            if (this.entityLinkBlockPos[i] == null) continue;
            if (this.metaTileEntity.getWorld().provider.getDimension() != this.entityLinkWorld[i]) {
                int fluidToConsume = this.fluidConsumption / this.linkedWorldsCount;
                FluidStack fluidStack = Nitrogen.getPlasma(fluidToConsume);
                if (fluidStack.isFluidStackIdentical(this.handler.getImportFluidTank().drain(fluidStack, false))) {
                    this.handler.getImportFluidTank().drain(fluidStack, true);
                } else continue;
            }
            final WorldServer world = DimensionManager.getWorld(this.entityLinkWorld[i]);
            if (world == null) continue;
            final Chunk chunk = world.getChunk(this.entityLinkBlockPos[i]);
            if (!chunk.isLoaded())
                chunk.onLoad();
            final TileEntity tileEntity = world.getTileEntity(this.entityLinkBlockPos[i]);
            final MetaTileEntity metaTileEntity = BlockMachine.getMetaTileEntity(world, this.entityLinkBlockPos[i]);
            final long energyToAdd = this.energyPerTick * this.entityEnergyAmps[i];
            if (tileEntity != null) {
                final IEnergyStorage RFContainer = tileEntity.getCapability(ENERGY, null);
                this.transferRF((int) energyToAdd, RFContainer);
            }
            if (metaTileEntity != null) {
                final IEnergyContainer EUContainer = metaTileEntity.getCapability(CAPABILITY_ENERGY_CONTAINER, null);
                this.transferEU(energyToAdd, EUContainer);
            }
        }
        return true;
    }

    private void transferRF(int energyToAdd, IEnergyStorage RFContainer) {
        if (RFContainer != null) {
            if (this.mode == 0) {
                final int energyRemainingToFill = RFContainer.getMaxEnergyStored() - RFContainer.getEnergyStored();
                if (RFContainer.getEnergyStored() < 1 || energyRemainingToFill != 0) {
                    final int energyExtracted = (int) this.handler.getInputEnergyContainer().removeEnergy(energyRemainingToFill / 4);
                    RFContainer.receiveEnergy(Math.abs(energyExtracted) * 4, false);
                }
            } else {
                final long energyRemainingToFill = this.handler.getOutputEnergyContainer().getEnergyCapacity() - this.handler.getOutputEnergyContainer().getEnergyStored();
                if (this.handler.getOutputEnergyContainer().getEnergyStored() < 1 || energyRemainingToFill != 0) {
                    final int energyExtracted = RFContainer.extractEnergy((int) Math.min(Integer.MAX_VALUE, Math.min(energyToAdd * 4L, energyRemainingToFill)), false);
                    this.handler.getOutputEnergyContainer().addEnergy(energyExtracted / 4);
                }
            }
        }
    }

    private void transferEU(long energyToAdd, IEnergyContainer EUContainer) {
        if (EUContainer != null) {
            if (this.mode == 0) {
                final long energyRemainingToFill = EUContainer.getEnergyCapacity() - EUContainer.getEnergyStored();
                if (EUContainer.getEnergyStored() < 1 || energyRemainingToFill != 0) {
                    final long energyExtracted = this.handler.getInputEnergyContainer().removeEnergy(Math.min(energyToAdd, energyRemainingToFill));
                    EUContainer.addEnergy(Math.abs(energyExtracted));
                }
            } else {
                final long energyRemainingToFill = this.handler.getOutputEnergyContainer().getEnergyCapacity() - this.handler.getOutputEnergyContainer().getEnergyStored();
                if (this.handler.getOutputEnergyContainer().getEnergyStored() < 1 || energyRemainingToFill != 0) {
                    final long energyExtracted = EUContainer.removeEnergy(Math.min(energyToAdd, energyRemainingToFill));
                    this.handler.getOutputEnergyContainer().addEnergy(Math.abs(energyExtracted));
                }
            }
        }
    }


    @Override
    public NBTTagCompound serializeNBT() {
        final NBTTagCompound data = super.serializeNBT();
        final NBTTagList linkList = new NBTTagList();
        for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
            if (this.entityLinkBlockPos[i] != null) {
                final NBTTagCompound tag = new NBTTagCompound();
                tag.setInteger("index", i);
                tag.setInteger("x", this.entityLinkBlockPos[i].getX());
                tag.setInteger("y", this.entityLinkBlockPos[i].getY());
                tag.setInteger("z", this.entityLinkBlockPos[i].getZ());
                tag.setInteger("world", this.entityLinkWorld[i]);
                tag.setInteger("energyAmps", this.entityEnergyAmps[i]);
                tag.setString("name", this.entityLinkName[i]);
                linkList.appendTag(tag);
            }
        }
        data.setTag("links", linkList);
        data.setInteger("blockPosSize", this.entityLinkBlockPos.length);
        if (this.linkData != null)
            data.setTag("link.XYZ", this.linkData);
        return data;
    }

    @Override
    public void deserializeNBT(NBTTagCompound data) {
        super.deserializeNBT(data);
        this.entityLinkName = new String[data.getInteger("blockPosSize")];
        this.entityLinkBlockPos = new BlockPos[data.getInteger("blockPosSize")];
        this.entityLinkWorld = new int[data.getInteger("blockPosSize")];
        this.entityEnergyAmps = new int[data.getInteger("blockPosSize")];
        final NBTTagList linkList = data.getTagList("links", Constants.NBT.TAG_COMPOUND);
        for (NBTBase nbtBase : linkList) {
            final NBTTagCompound tag = (NBTTagCompound) nbtBase;
            int i = tag.getInteger("index");
            this.entityLinkBlockPos[i] = new BlockPos(tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));
            this.entityLinkWorld[i] = tag.getInteger("world");
            this.entityEnergyAmps[i] = tag.getInteger("energyAmps");
            this.entityLinkName[i] = tag.getString("name");
        }
        if (data.hasKey("link.XYZ"))
            this.linkData = data.getCompoundTag("link.XYZ");
    }

    @Override
    public void receiveCustomData(int id, PacketBuffer buffer) {
        super.receiveCustomData(id, buffer);
        switch (id) {
            case 4:
                final int index = buffer.readInt();
                final String name = buffer.readString(Short.MAX_VALUE);
                final int worldID = buffer.readInt();
                final int amps = buffer.readInt();
                final BlockPos pos = buffer.readBlockPos();
                this.setPosition(index, name, worldID, amps, pos);
                break;
            case 5:
                this.removePosition(buffer.readInt());
                break;
            case 6:
                this.reinitializePosition(buffer.readInt());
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
        buffer.writeInt(this.entityLinkWorld.length);
        for (int worldID : this.entityLinkWorld) {
            buffer.writeInt(worldID);
        }
        buffer.writeInt(this.entityEnergyAmps.length);
        for (int amps : this.entityEnergyAmps) {
            buffer.writeInt(amps);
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
        this.entityLinkWorld = new int[buffer.readInt()];
        for (int i = 0; i < this.entityLinkWorld.length; i++) {
            this.entityLinkWorld[i] = buffer.readInt();
        }
        this.entityEnergyAmps = new int[buffer.readInt()];
        for (int i = 0; i < this.entityEnergyAmps.length; i++) {
            this.entityEnergyAmps[i] = buffer.readInt();
        }
        this.entityLinkBlockPos = new BlockPos[buffer.readInt()];
        for (int i = 0; i < this.entityLinkBlockPos.length; i++) {
            if (buffer.readBoolean())
                this.entityLinkBlockPos[i] = buffer.readBlockPos();
        }
    }

    public void renameLink(String name, String id) {
        int index = id.lastIndexOf(";");
        index = Integer.parseInt(id.substring(index + 1));
        this.setPosition(index, name, this.entityLinkWorld[index], this.entityEnergyAmps[index], this.entityLinkBlockPos[index]);
    }

    private void updateTotalEnergyPerTick() {
        final int amps = Arrays.stream(this.entityEnergyAmps).sum();
        final int dimensionID = this.metaTileEntity.getWorld().provider.getDimension();
        this.linkedWorldsCount = (int) Arrays.stream(this.entityLinkWorld).filter(id -> id != dimensionID && id != Integer.MIN_VALUE).count();
        this.fluidConsumption = 10 * this.linkedWorldsCount;
        this.energyPerTickCached = (long) Math.max(1, ((Math.pow(4, this.handler.getTier()) * 8) * amps) / this.maxProgress);
        this.energyPerTick = this.energyPerTickCached;
        this.metaTileEntity.markDirty();
    }

    public void setPosition(int index, String name, int worldID, int amps, BlockPos pos) {
        this.entityLinkName[index] = name;
        this.entityLinkWorld[index] = worldID;
        this.entityEnergyAmps[index] = amps;
        this.entityLinkBlockPos[index] = pos;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(4, buffer -> {
                buffer.writeInt(index);
                buffer.writeString(name);
                buffer.writeInt(worldID);
                buffer.writeInt(amps);
                buffer.writeBlockPos(pos);
            });
            this.updateTotalEnergyPerTick();
        }
    }

    public void removePosition(int index) {
        this.entityLinkName[index] = null;
        this.entityLinkWorld[index] = Integer.MIN_VALUE;
        this.entityEnergyAmps[index] = 0;
        this.entityLinkBlockPos[index] = null;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(5, buffer -> buffer.writeInt(index));
            this.updateTotalEnergyPerTick();
        }
    }

    public void reinitializePosition(int linkAmount) {
        this.entityLinkName = Arrays.copyOf(this.entityLinkName, linkAmount);
        this.entityLinkBlockPos = Arrays.copyOf(this.entityLinkBlockPos, linkAmount);
        this.entityEnergyAmps = Arrays.copyOf(this.entityEnergyAmps, linkAmount);
        this.entityLinkWorld = Arrays.copyOf(this.entityLinkWorld, linkAmount);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(6, buffer -> buffer.writeInt(linkAmount));
            this.updateTotalEnergyPerTick();
        }
    }

    public void setReset(boolean reset) {
        Arrays.fill(this.entityLinkName, null);
        Arrays.fill(this.entityLinkBlockPos, null);
        Arrays.fill(this.entityLinkWorld, Integer.MIN_VALUE);
        Arrays.fill(this.entityEnergyAmps, 0);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(7, buffer -> {});
            this.linkData.setInteger("I", this.entityLinkBlockPos.length);
            this.updateTotalEnergyPerTick();
        }
    }

    public void setLinkData(NBTTagCompound linkData) {
        this.linkData = linkData;
        this.metaTileEntity.markDirty();
    }

    public NBTTagCompound getLinkData() {
        return this.linkData;
    }

    public int getFluidConsumption() {
        return this.fluidConsumption;
    }

    public String[] getEntityLinkName() {
        return this.entityLinkName;
    }

    public BlockPos[] getEntityLinkBlockPos() {
        return this.entityLinkBlockPos;
    }

    public int[] getEntityLinkWorld() {
        return this.entityLinkWorld;
    }

    public int[] getEntityEnergyAmps() {
        return this.entityEnergyAmps;
    }

    @Override
    public void setWorkingEnabled(boolean isWorking) {
        super.setWorkingEnabled(isWorking);
        this.updateTotalEnergyPerTick();
    }
}
