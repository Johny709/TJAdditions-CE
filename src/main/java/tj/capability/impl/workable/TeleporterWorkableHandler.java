package tj.capability.impl.workable;

import gregtech.api.metatileentity.MetaTileEntity;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.Teleporter;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.Constants;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;
import tj.TJ;
import tj.capability.AbstractWorkableHandler;
import tj.capability.IMachineHandler;
import tj.util.TJItemUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

public class TeleporterWorkableHandler extends AbstractWorkableHandler<IMachineHandler> {

    private static final Random random = new Random();
    private static final Int2ObjectMap<ItemStack> ARTIFACTS_MAP = new Int2ObjectOpenHashMap<>();
    private static boolean INITIALIZE_ARTIFACTS;
    private final Object2ObjectMap<String, Pair<Integer, BlockPos>> posMap = new Object2ObjectOpenHashMap<>();
    private final Queue<Triple<Entity, Integer, BlockPos>> queueTeleport = new ArrayDeque<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private long energyPerTickCached;
    private NBTTagCompound linkData;
    private String selectedPosName;

    public TeleporterWorkableHandler(MetaTileEntity metaTileEntity) {
        super(metaTileEntity);
        this.maxProgress = 1;
    }

    @Override
    public void initialize(int busCount) {
        super.initialize(busCount);
        this.updateEnergyPerTick();
        if (!INITIALIZE_ARTIFACTS) {
            INITIALIZE_ARTIFACTS = true;
            try {
                final SAXParser parser = SAXParserFactory.newInstance().newSAXParser();
                parser.parse("config/advRocketry/planetDefs.xml", new ARPlanetXMLHandler());
                TJ.logger.info("Parsed config/advRocketry/planetDefs.xml successfully");
            } catch (Exception e) {
                TJ.logger.info("Error: Failed to parse config/advRocketry/planetDefs.xml");
                TJ.logger.info(e.getMessage());
            }
        }
    }

    @Override
    protected boolean startRecipe() {
        this.energyPerTick = this.energyPerTickCached;
        if (!this.queueTeleport.isEmpty())
            this.transportEntity();
        return true;
    }

    @Override
    protected boolean completeRecipe() {
        final Pair<Integer, BlockPos> worldPos = this.posMap.get(this.selectedPosName);
        if (worldPos != null && this.queueTeleport.isEmpty()) {
            final int worldID = worldPos.getLeft();
            final World world = DimensionManager.getWorld(worldID);
            if (world == null) {
                DimensionManager.initDimension(worldID);
                DimensionManager.keepDimensionLoaded(worldID, true);
            }
            if (world != null) {
                final BlockPos targetPos = worldPos.getValue();
                this.pos.setPos(this.metaTileEntity.getPos().getX(), this.metaTileEntity.getPos().getY() + 1, this.metaTileEntity.getPos().getZ());
                final ClassInheritanceMultiMap<Entity>[] entityLists = this.metaTileEntity.getWorld().getChunk(this.pos).getEntityLists();
                for (ClassInheritanceMultiMap<Entity> entities : entityLists) {
                    for (Entity entity : entities) {
                        final BlockPos entityPos = entity.getPosition();
                        final int entityX = entityPos.getX();
                        final int entityY = entityPos.getY();
                        final int entityZ = entityPos.getZ();
                        if (entityX == this.pos.getX() && entityY == this.pos.getY() && entityZ == this.pos.getZ())
                            this.queueTeleport.add(new ImmutableTriple<>(entity, worldID, targetPos));
                    }
                }
            }
        }
        return true;
    }

    private void transportEntity() {
        final Triple<Entity, Integer, BlockPos> entityPos = this.queueTeleport.poll();
        final Entity entity = entityPos.getLeft();
        final WorldServer world = DimensionManager.getWorld(entityPos.getMiddle());
        if (entity == null || world == null) return;
        final BlockPos pos = entityPos.getRight();
        final int worldID = world.provider.getDimension();
        final ItemStack artifact = getArtifact(worldID);
        if (!artifact.isEmpty()) {
            boolean foundArtifact = false;
            for (int i = 0; i < this.metaTileEntity.getImportItems().getSlots(); i++) {
                final ItemStack slotStack = this.metaTileEntity.getImportItems().getStackInSlot(i);
                if (slotStack.isItemEqual(artifact)) {
                    foundArtifact = true;
                    break;
                }
            }
            if (!foundArtifact) {
                entity.sendMessage(new TextComponentTranslation("tj.multiblock.teleporter.artifact_missing", artifact.getDisplayName()));
                return;
            }
        }
        long energyX = Math.abs(pos.getX() - this.metaTileEntity.getPos().getX()) * 1000L;
        long energyY = Math.abs(pos.getY() - this.metaTileEntity.getPos().getY()) * 1000L;
        long energyZ = Math.abs(pos.getZ() - this.metaTileEntity.getPos().getZ()) * 1000L;
        boolean interDimensional = false;
        if (worldID != this.metaTileEntity.getWorld().provider.getDimension()) {
            interDimensional = true;
            energyX = Math.abs(pos.getX() * 1000);
            energyY = Math.abs(pos.getY() * 1000);
            energyZ = Math.abs(pos.getZ() * 1000);
        }

        final long totalEnergyConsumption = 1000000 + energyX + energyY + energyZ;
        if (this.handler.getInputEnergyContainer().removeEnergy(totalEnergyConsumption) != -totalEnergyConsumption) {
            entity.sendMessage(new TextComponentTranslation("gregtech.multiblock.not_enough_energy")
                    .appendText("\n")
                    .appendSibling(new TextComponentTranslation("tj.multiblock.teleporter.fail")));
            return;
        }
        this.generateParticles(this.metaTileEntity.getWorld(), entity, this.metaTileEntity.getPos().getX(), this.metaTileEntity.getPos().getY(),
                this.metaTileEntity.getPos().getZ());

        if (interDimensional) {
            entity.setWorld(world);
            entity.changeDimension(worldID, new Teleporter(world) {
                @Override
                public void placeEntity(@Nonnull World world, @Nonnull Entity entity, float yaw) {
                    entity.setLocationAndAngles(pos.getX(), pos.getY(), pos.getZ(), entity.rotationYaw, 0.0F);
                    entity.motionX = 0.0D;
                    entity.motionY = 0.0D;
                    entity.motionZ = 0.0D;
                }
            });
        } else entity.setPositionAndUpdate(pos.getX(), pos.getY(), pos.getZ());
        if (entity instanceof EntityPlayer)
            ((EntityPlayer) entity).closeScreen();
        this.generateParticles(world, entity, pos.getX(), pos.getY(), pos.getZ());
        entity.sendMessage(new TextComponentTranslation("tj.multiblock.teleporter.success"));

        DimensionManager.keepDimensionLoaded(worldID, false);
    }

    private void generateParticles(World world, Entity entity, int posX, int posY, int posZ) {
        for (int i = 0; i < 128; ++i) {
            final double d6 = (double) i / 127.0D;
            final float f = (random.nextFloat() - 0.5F) * 0.2F;
            final float f1 = (random.nextFloat() - 0.5F) * 0.2F;
            final float f2 = (random.nextFloat() - 0.5F) * 0.2F;
            final double d3 = (double) posX + (posX - (double) posX) * d6 + (random.nextDouble() - 0.5D) * (double) entity.width * 2.0D;
            final double d4 = (double) posY + (posY - (double) posY) * d6 + random.nextDouble() * (double) entity.height;
            final double d5 = (double) posZ + (posZ - (double) posZ) * d6 + (random.nextDouble() - 0.5D) * (double) entity.width * 2.0D;
            world.spawnParticle(EnumParticleTypes.PORTAL, d3, d4, d5, f, f1, f2);
        }
    }

    @Override
    public NBTTagCompound serializeNBT() {
        final NBTTagCompound data = super.serializeNBT();
        final NBTTagList posList = new NBTTagList();
        for (Map.Entry<String, Pair<Integer, BlockPos>> posEntry : this.posMap.entrySet()) {
            final String name = posEntry.getKey();
            final int worldID = posEntry.getValue().getLeft();
            final int x = posEntry.getValue().getRight().getX();
            final int y = posEntry.getValue().getRight().getY();
            final int z = posEntry.getValue().getRight().getZ();

            final NBTTagCompound posTag = new NBTTagCompound();
            posTag.setString("name", name);
            posTag.setInteger("world", worldID);
            posTag.setInteger("x", x);
            posTag.setInteger("y", y);
            posTag.setInteger("z", z);
            posList.appendTag(posTag);
        }
        data.setTag("posList", posList);
        if (this.selectedPosName != null)
            data.setString("selectedPos", this.selectedPosName);
        if (this.linkData != null)
            data.setTag("link.XYZ", this.linkData);
        return data;
    }

    @Override
    public void deserializeNBT(NBTTagCompound data) {
        super.deserializeNBT(data);
        this.selectedPosName = data.getString("selectedPos");
        if (data.hasKey("link.XYZ"))
            this.linkData = data.getCompoundTag("link.XYZ");
        if (!data.hasKey("posList")) return;
        final NBTTagList posList = data.getTagList("posList", Constants.NBT.TAG_COMPOUND);
        for (NBTBase compound : posList) {
            final NBTTagCompound tag = (NBTTagCompound) compound;
            final String name = tag.getString("name");
            final int worldID = tag.getInteger("world");
            final BlockPos pos = new BlockPos(tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));
            this.posMap.put(name, new ImmutablePair<>(worldID, pos));
        }
    }

    @Override
    public void receiveCustomData(int id, PacketBuffer buffer) {
        super.receiveCustomData(id, buffer);
        switch (id) {
            case 4:
                final String name = buffer.readString(Short.MAX_VALUE);
                final int worldID = buffer.readInt();
                final BlockPos pos = buffer.readBlockPos();
                this.setPosition(name, worldID, pos);
                break;
            case 5:
                this.removePosition(buffer.readString(Short.MAX_VALUE));
                break;
            case 6:
                this.setReset(true);
                break;
        }
    }

    @Override
    public void writeInitialData(PacketBuffer buffer) {
        super.writeInitialData(buffer);
        buffer.writeInt(this.posMap.size());
        for (Object2ObjectMap.Entry<String, Pair<Integer, BlockPos>> entry : this.posMap.object2ObjectEntrySet()) {
            buffer.writeString(entry.getKey());
            buffer.writeInt(entry.getValue().getKey());
            buffer.writeBlockPos(entry.getValue().getValue());
        }
    }

    @Override
    public void receiveInitialData(PacketBuffer buffer) {
        super.receiveInitialData(buffer);
        final int size = buffer.readInt();
        for (int i = 0; i < size; i++) {
            final String name = buffer.readString(Short.MAX_VALUE);
            final int worldID = buffer.readInt();
            final BlockPos pos = buffer.readBlockPos();
            this.posMap.put(name, ImmutablePair.of(worldID, pos));
        }
    }

    private void updateEnergyPerTick() {
        this.energyPerTickCached = (long) Math.max(1, (Math.pow(4, this.handler.getTier()) * 8) / this.maxProgress);
        this.energyPerTick = this.energyPerTickCached;
        this.metaTileEntity.markDirty();
    }

    public void renameLink(String name, String id) {
        final Pair<Integer, BlockPos> pos = this.posMap.get(id);
        this.removePosition(id);
        this.setPosition(name, pos.getKey(), pos.getValue());
    }

    public void setPosition(String name, int worldID, BlockPos pos) {
        this.posMap.put(name, ImmutablePair.of(worldID, pos));
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(4, buffer -> {
                buffer.writeString(name);
                buffer.writeInt(worldID);
                buffer.writeBlockPos(pos);
            });
            this.linkData.setInteger("I", 1);
            this.metaTileEntity.markDirty();
        }
    }

    public void removePosition(String name) {
        this.posMap.remove(name);
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(5, buffer -> buffer.writeString(name));
            this.metaTileEntity.markDirty();
        }
    }

    public void setReset(boolean reset) {
        this.posMap.clear();
        if (!this.metaTileEntity.getWorld().isRemote) {
            this.writeCustomData(6, buffer -> {});
            this.linkData.setInteger("I", 1);
        }
    }

    public void setLinkData(NBTTagCompound linkData) {
        this.linkData = linkData;
        this.metaTileEntity.markDirty();
    }

    @Nullable
    public NBTTagCompound getLinkData() {
        return this.linkData;
    }

    public static ItemStack getArtifact(int worldID) {
        return ARTIFACTS_MAP.getOrDefault(worldID, ItemStack.EMPTY);
    }

    public Object2ObjectMap<String, Pair<Integer, BlockPos>> getPosMap() {
        return this.posMap;
    }

    public Queue<Triple<Entity, Integer, BlockPos>> getQueueTeleport() {
        return this.queueTeleport;
    }

    public void setSelectedPosName(String selectedPosName) {
        this.selectedPosName = selectedPosName;
    }

    public String getSelectedPosName() {
        return this.selectedPosName;
    }

    @Override
    public void setMaxProgress(int maxProgress) {
        super.setMaxProgress(maxProgress);
        this.updateEnergyPerTick();
    }

    private static class ARPlanetXMLHandler extends DefaultHandler {

        private int worldID;
        private boolean canAdd;

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            if ("planet".equals(qName))
                worldID = Integer.parseInt(attributes.getValue("DIMID"));
            if ("artifact".equals(qName))
                canAdd = true;
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            final String[] artifact = new String(ch, start, length).split(" ");
            if (canAdd) {
                canAdd = false;
                final ItemStack stack = artifact.length == 1 ? TJItemUtils.getItemStackFromName(artifact[0]) :
                        TJItemUtils.getItemStackFromName(artifact[0], 1, Integer.parseInt(artifact[1]));
                ARTIFACTS_MAP.put(worldID, stack);
            }
        }
    }
}
