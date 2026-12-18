package tj.capability.impl.workable;

import gregtech.api.capability.IElectricItem;
import gregtech.api.metatileentity.MetaTileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import tj.capability.AbstractWorkableHandler;
import tj.capability.IMachineHandler;
import tj.util.TJItemUtils;
import tj.util.PlayerWorldIDData;

import javax.annotation.Nonnull;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

import static gregtech.api.capability.GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM;
import static gregtech.api.unification.material.Materials.Nitrogen;
import static net.minecraftforge.energy.CapabilityEnergy.ENERGY;
import static tj.capability.impl.workable.BatteryChargerWorkableHandler.TransferMode.INPUT;

public class BatteryChargerWorkableHandler extends AbstractWorkableHandler<IMachineHandler> {

    private boolean transferToOutput;
    private TransferMode transferMode = INPUT;
    @Nonnull
    private EntityPlayer[] linkedPlayers = new EntityPlayer[0];
    @Nonnull
    private UUID[] linkedPlayersID = new UUID[0];
    @Nonnull
    private String[] entityLinkName = new String[0];
    @Nonnull
    private int[] entityLinkWorld = new int[0];
    private long energyPerTickCached;
    private int fluidConsumption;
    private NBTTagCompound linkData;

    public BatteryChargerWorkableHandler(MetaTileEntity metaTileEntity) {
        super(metaTileEntity);
        this.maxProgress = 1;
    }

    @Override
    public void initialize(int busCount) {
        super.initialize(busCount);
        this.reinitializePosition(this.handler.getTier());
    }

    @Override
    protected boolean startRecipe() {
        this.energyPerTick = this.energyPerTickCached;
        return true;
    }

    @Override
    protected void progressRecipe(int progress) {
        this.progress++;
        if (this.metaTileEntity.getOffsetTimer() > 100 && this.metaTileEntity.getOffsetTimer() % 200 == 0)
            this.playerLinkUpdate();
    }

    @Override
    protected boolean completeRecipe() {
        for (int i = 0; i < this.linkedPlayers.length; i++) {
            final EntityPlayer linkedPlayer = this.linkedPlayers[i];
            if (linkedPlayer == null) continue;

            if (this.metaTileEntity.getWorld().provider.getDimension() != linkedPlayer.world.provider.getDimension()) {
                final FluidStack fluidStack = Nitrogen.getPlasma(this.fluidConsumption);
                if (fluidStack.isFluidStackIdentical(this.handler.getImportFluidTank().drain(fluidStack, false)))
                    this.handler.getImportFluidTank().drain(fluidStack, true);
                else continue;
            }

            for (int j = 0; j < linkedPlayer.inventory.armorInventory.size(); j++) {
                final ItemStack stack = linkedPlayer.inventory.armorInventory.get(j);
                if (stack.isEmpty()) continue;
                final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                this.transferRF((int) this.energyPerTick, RFContainer, this.transferMode, stack, false);

                final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                this.transferEU(this.energyPerTick, EUContainer, this.transferMode, stack, false);
            }

            for (int j = 0; j < linkedPlayer.inventory.mainInventory.size(); j++) {
                final ItemStack stack = linkedPlayer.inventory.mainInventory.get(j);
                if (stack.isEmpty()) continue;
                final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                this.transferRF((int) this.energyPerTick, RFContainer, this.transferMode, stack, false);

                final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                this.transferEU(this.energyPerTick, EUContainer, this.transferMode, stack, false);
            }

            for (int j = 0; j < linkedPlayer.inventory.offHandInventory.size(); j++) {
                final ItemStack stack = linkedPlayer.inventory.offHandInventory.get(j);
                if (stack.isEmpty()) continue;
                final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                this.transferRF((int) this.energyPerTick, RFContainer, this.transferMode, stack, false);

                final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                this.transferEU(this.energyPerTick, EUContainer, this.transferMode, stack, false);
            }
        }
        for (int i = 0; i < this.handler.getImportItemInventory().getSlots(); i++) {
            final ItemStack stack = this.handler.getImportItemInventory().getStackInSlot(i);
            if (stack.isEmpty()) continue;

            final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
            this.transferRF((int) this.energyPerTick, RFContainer, this.transferMode, stack, this.transferToOutput);

            final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
            this.transferEU(this.energyPerTick, EUContainer, this.transferMode, stack, this.transferToOutput);
        }
        return true;
    }

    private void playerLinkUpdate() {
        this.writeCustomData(8, buffer -> {
            buffer.writeInt(this.linkedPlayersID.length);
            for (int i = 0; i < this.linkedPlayersID.length; i++) {
                buffer.writeBoolean(this.linkedPlayersID[i] != null);
                if (this.linkedPlayersID[i] == null) continue;

                final int worldID = PlayerWorldIDData.getINSTANCE().getPlayerWorldIdMap().get(this.linkedPlayersID[i]);
                this.linkedPlayers[i] = DimensionManager.getWorld(worldID).getPlayerEntityByUUID(this.linkedPlayersID[i]);
                this.entityLinkWorld[i] = worldID;
                buffer.writeUniqueId(this.linkedPlayersID[i]);
                buffer.writeInt(worldID);
            }
        });
    }

    private void transferRF(int energyToAdd, IEnergyStorage RFContainer, TransferMode transferMode, ItemStack stack, boolean transferToOutput) {
        if (RFContainer == null) return;
        if (transferMode == INPUT) {
            final int energyRemainingToFill = RFContainer.getMaxEnergyStored() - RFContainer.getEnergyStored();
            if (RFContainer.getEnergyStored() < 1 || energyRemainingToFill != 0) {
                final int energyInserted = Math.min(energyToAdd, energyRemainingToFill);
                RFContainer.receiveEnergy((int) Math.abs(this.handler.getInputEnergyContainer().removeEnergy(energyInserted / 4) * 4), false);
            }
        } else {
            final long energyRemainingToFill = (this.handler.getOutputEnergyContainer().getEnergyCapacity() -
                    this.handler.getOutputEnergyContainer().getEnergyStored());
            if (this.handler.getOutputEnergyContainer().getEnergyStored() < 1 || energyRemainingToFill != 0) {
                final int energyExtracted = RFContainer.extractEnergy((int) Math.min(Integer.MAX_VALUE, Math.min(energyToAdd * 4L, energyRemainingToFill)),
                        false);
                this.handler.getOutputEnergyContainer().addEnergy(energyExtracted / 4);
            }
        }
        if (transferToOutput && (transferMode == INPUT ? RFContainer.getEnergyStored() == RFContainer.getMaxEnergyStored() : RFContainer.getEnergyStored() < 1) &&
                TJItemUtils.insertIntoItemHandlerNotifiable(this.handler.getExportItemInventory(), stack, true).getCount() != stack.getCount()) {
            final int remaining = TJItemUtils.insertIntoItemHandlerNotifiable(this.handler.getExportItemInventory(), stack.copy(), false).getCount();
            stack.setCount(remaining);
        }
    }

    private void transferEU(long energyToAdd, IElectricItem EUContainer, TransferMode transferMode, ItemStack stack, boolean transferToOutput) {
        if (EUContainer == null) return;
        if (transferMode == INPUT) {
            final long energyRemainingToFill = EUContainer.getMaxCharge() - EUContainer.getCharge();
            if (EUContainer.getCharge() < 1 || energyRemainingToFill != 0) {
                final long energyInserted = Math.min(energyRemainingToFill, energyToAdd);
                EUContainer.charge(Math.abs(this.handler.getInputEnergyContainer().removeEnergy(energyInserted)), this.handler.getTier(), true, false);
            }
        } else {
            final long energyRemainingToFill = this.handler.getOutputEnergyContainer().getEnergyCapacity() -
                    this.handler.getOutputEnergyContainer().getEnergyStored();
            if (this.handler.getOutputEnergyContainer().getEnergyStored() < 1 || energyRemainingToFill != 0) {
                final long energyExtracted = EUContainer.discharge(Math.min(energyRemainingToFill, energyToAdd), this.handler.getTier(), true, true,false);
                this.handler.getOutputEnergyContainer().addEnergy(energyExtracted);
            }
        }
        if (transferToOutput && (transferMode == INPUT ? EUContainer.getCharge() == EUContainer.getMaxCharge() : EUContainer.getCharge() < 1) &&
                TJItemUtils.insertIntoItemHandlerNotifiable(this.handler.getExportItemInventory(), stack, true).getCount() != stack.getCount()) {
            final int remaining = TJItemUtils.insertIntoItemHandlerNotifiable(this.handler.getExportItemInventory(), stack.copy(), false).getCount();
            stack.setCount(remaining);
        }
    }

    @Override
    public NBTTagCompound serializeNBT() {
        final NBTTagCompound data = super.serializeNBT();
        final NBTTagList linkList = new NBTTagList();
        for (int i = 0; i < this.linkedPlayersID.length; i++) {
            if (this.linkedPlayersID[i] != null) {
                final NBTTagCompound tag = new NBTTagCompound();
                tag.setInteger("index", i);
                tag.setUniqueId("playerID", this.linkedPlayersID[i]);
                tag.setString("name", this.entityLinkName[i]);
                tag.setInteger("world", this.entityLinkWorld[i]);
                linkList.appendTag(tag);
            }
        }
        data.setTag("links", linkList);
        data.setInteger("transferMode", this.transferMode.ordinal());
        data.setBoolean("transferToOutput", this.transferToOutput);
        data.setInteger("linkPlayersSize", this.linkedPlayersID.length);
        if (this.linkData != null)
            data.setTag("link.XYZ", this.linkData);
        return data;
    }

    @Override
    public void deserializeNBT(NBTTagCompound data) {
        super.deserializeNBT(data);
        this.transferMode = TransferMode.values()[data.getInteger("transferMode")];
        this.transferToOutput = data.getBoolean("transferToOutput");
        this.linkedPlayers = new EntityPlayer[data.getInteger("linkPlayersSize")];
        this.linkedPlayersID = new UUID[data.getInteger("linkPlayersSize")];
        this.entityLinkName = new String[data.getInteger("linkPlayersSize")];
        this.entityLinkWorld = new int[data.getInteger("linkPlayersSize")];
        final NBTTagList linkList = data.getTagList("links", Constants.NBT.TAG_COMPOUND);
        for (NBTBase nbtBase : linkList) {
            final NBTTagCompound tag = (NBTTagCompound) nbtBase;
            final int i = tag.getInteger("index");
            this.linkedPlayersID[i] = tag.getUniqueId("playerID");
            this.entityLinkName[i] = tag.getString("name");
            this.entityLinkWorld[i] = tag.getInteger("world");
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
                final UUID uuid = buffer.readUniqueId();
                final String name = buffer.readString(Short.MAX_VALUE);
                final int worldID = buffer.readInt();
                this.setPosition(index, uuid, name, worldID);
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
            case 8:
                final int size = buffer.readInt();
                for (int i = 0; i < size; i++) {
                    if (buffer.readBoolean()) {
                        final UUID uuid1 = buffer.readUniqueId();
                        final int worldID1 = buffer.readInt();
                        this.linkedPlayers[i] = Minecraft.getMinecraft().world.getPlayerEntityByUUID(uuid1);
                        this.entityLinkWorld[i] = worldID1;
                    }
                }
                break;
        }
    }

    @Override
    public void writeInitialData(PacketBuffer buffer) {
        super.writeInitialData(buffer);
        buffer.writeInt(this.linkedPlayers.length);
        buffer.writeInt(this.linkedPlayersID.length);
        for (UUID uuid : this.linkedPlayersID) {
            buffer.writeBoolean(uuid != null);
            if (uuid != null)
                buffer.writeUniqueId(uuid);
        }
        buffer.writeInt(this.entityLinkName.length);
        for (String name : this.entityLinkName) {
            buffer.writeBoolean(name != null);
            if (name != null)
                buffer.writeString(name);
        }
        buffer.writeInt(this.entityLinkWorld.length);
        for (int worldID : this.entityLinkWorld)
            buffer.writeInt(worldID);
    }

    @Override
    public void receiveInitialData(PacketBuffer buffer) {
        super.receiveInitialData(buffer);
        this.linkedPlayers = new EntityPlayer[buffer.readInt()];
        this.linkedPlayersID = new UUID[buffer.readInt()];
        for (int i = 0; i < this.linkedPlayersID.length; i++) {
            if (buffer.readBoolean())
                this.linkedPlayersID[i] = buffer.readUniqueId();
        }
        this.entityLinkName = new String[buffer.readInt()];
        for (int i = 0; i < this.entityLinkName.length; i++) {
            if (buffer.readBoolean())
                this.entityLinkName[i] = buffer.readString(Short.MAX_VALUE);
        }
        this.entityLinkWorld = new int[buffer.readInt()];
        for (int i = 0; i < this.entityLinkWorld.length; i++) {
            this.entityLinkWorld[i] = buffer.readInt();
        }
    }

    public void renameLink(String name, String id) {
        int index = id.lastIndexOf(";");
        index = Integer.parseInt(id.substring(index + 1));
        this.setPosition(index, this.linkedPlayersID[index], name, this.entityLinkWorld[index]);
    }

    private void updateTotalEnergyPerTick() {
        final int dimensionID = this.metaTileEntity.getWorld().provider.getDimension();
        final int linkedWorldsCount = (int) Arrays.stream(this.entityLinkWorld).filter(id -> id != dimensionID && id != Integer.MIN_VALUE).count();
        this.fluidConsumption = 10 * linkedWorldsCount;
        final int slots = this.handler.getImportItemInventory().getSlots();
        final long amps = slots + Arrays.stream(this.linkedPlayersID).filter(Objects::nonNull).count();
        this.energyPerTickCached = (long) Math.max(1, ((Math.pow(4, this.handler.getTier()) * 8) * amps) / this.maxProgress);
        this.energyPerTick = this.energyPerTickCached;
        this.metaTileEntity.markDirty();
    }

    public void setPosition(int index, UUID uuid, String name, int worldID) {
        this.linkedPlayersID[index] = uuid;
        this.entityLinkName[index] = name;
        this.entityLinkWorld[index] = worldID;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.linkedPlayers[index] = this.metaTileEntity.getWorld().getPlayerEntityByUUID(uuid);
            this.writeCustomData(4, buffer -> {
                buffer.writeInt(index);
                buffer.writeUniqueId(uuid);
                buffer.writeString(name);
                buffer.writeInt(worldID);
            });
            this.updateTotalEnergyPerTick();
        } else this.linkedPlayers[index] = Minecraft.getMinecraft().world.getPlayerEntityByUUID(uuid);
    }

    public void removePosition(int index) {
        this.linkedPlayers[index] = null;
        this.linkedPlayersID[index] = null;
        this.entityLinkName[index] = null;
        this.entityLinkWorld[index] = Integer.MIN_VALUE;
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(5, buffer -> buffer.writeInt(index));
            this.updateTotalEnergyPerTick();
        }
    }

    private void reinitializePosition(int tier) {
        this.linkedPlayers = Arrays.copyOf(this.linkedPlayers, tier);
        this.linkedPlayersID = Arrays.copyOf(this.linkedPlayersID, tier);
        this.entityLinkName = Arrays.copyOf(this.entityLinkName, tier);
        this.entityLinkWorld = Arrays.copyOf(this.entityLinkWorld, tier);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(6, buffer -> buffer.writeInt(tier));
            this.updateTotalEnergyPerTick();
        }
    }

    public void setReset(boolean reset) {
        Arrays.fill(this.linkedPlayers, null);
        Arrays.fill(this.linkedPlayersID, null);
        Arrays.fill(this.entityLinkName, null);
        Arrays.fill(this.entityLinkWorld, Integer.MIN_VALUE);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(7, buffer -> {});
            this.linkData.setInteger("I", this.linkedPlayersID.length);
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

    public String[] getEntityLinkName() {
        return this.entityLinkName;
    }

    public int[] getEntityLinkWorld() {
        return this.entityLinkWorld;
    }

    public EntityPlayer[] getLinkedPlayers() {
        return this.linkedPlayers;
    }

    public UUID[] getLinkedPlayersID() {
        return this.linkedPlayersID;
    }

    public int getFluidConsumption() {
        return this.fluidConsumption;
    }

    public boolean isTransferToOutput() {
        return this.transferToOutput;
    }

    @Override
    public void setMaxProgress(int maxProgress) {
        super.setMaxProgress(maxProgress);
        this.updateTotalEnergyPerTick();
    }

    public void setTransferToOutput(boolean transferToOutput) {
        this.transferToOutput = transferToOutput;
    }

    public void setTransferMode(TransferMode transferMode) {
        this.transferMode = transferMode;
    }

    public TransferMode getTransferMode() {
        return this.transferMode;
    }

    public enum TransferMode {
        INPUT,
        OUTPUT
    }
}
