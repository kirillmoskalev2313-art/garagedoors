package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.UUID;

/** Данные ворот лежат в блоке x=0, y=0. Часть: 0 - ворота, 1 - калитка. */
public class GarageDoorEntity extends BlockEntity {
    public static final class Part {
        @Nullable UUID lock;
        boolean locked;
        int rust;
        int color = -1;
    }

    private final Part[] parts = {new Part(), new Part()};
    private float leaf, leafOld, wicket, wicketOld, bolt, boltOld;

    public GarageDoorEntity(BlockPos pos, BlockState s) {
        super(GarageDoors.DOOR_TILE.get(), pos, s);
        leaf = leafOld = s.getValue(GarageDoorBlock.OPEN) ? 1F : 0F;
        wicket = wicketOld = s.getValue(GarageDoorBlock.WICKET) ? 1F : 0F;
        bolt = boltOld = s.getValue(GarageDoorBlock.LOCKED) ? 1F : 0F;
    }

    public Part part(int i) {
        return parts[i];
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        for (int i = 0; i < 2; i++) {
            CompoundTag t = new CompoundTag();
            Part p = parts[i];
            if (p.lock != null) t.putUUID("lock", p.lock);
            t.putBoolean("locked", p.locked);
            t.putInt("rust", p.rust);
            t.putInt("color", p.color);
            tag.put("part" + i, t);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int i = 0; i < 2; i++) {
            if (!tag.contains("part" + i)) continue;
            CompoundTag t = tag.getCompound("part" + i);
            Part p = parts[i];
            p.lock = t.hasUUID("lock") ? t.getUUID("lock") : null;
            p.locked = t.getBoolean("locked");
            p.rust = t.getInt("rust");
            p.color = t.getInt("color");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public static void tick(Level level, BlockPos pos, BlockState s, GarageDoorEntity d) {
        d.leafOld = d.leaf;
        d.wicketOld = d.wicket;
        d.boltOld = d.bolt;
        // ржавчина замедляет движение
        BlockEntity be = level.getBlockEntity(GarageDoorBlock.origin(s, pos));
        int gateRust = be instanceof GarageDoorEntity g ? g.parts[0].rust : 0;
        int wicketRust = be instanceof GarageDoorEntity g2 ? g2.parts[1].rust : 0;
        boolean wicketOpen = s.getValue(GarageDoorBlock.WICKET);
        d.wicket = Mth.approach(d.wicket, wicketOpen ? 1F : 0F, 0.1F / (1F + 0.6F * wicketRust));
        d.bolt = Mth.approach(d.bolt, s.getValue(GarageDoorBlock.LOCKED) ? 1F : 0F, 0.1F);
        if (wicketOpen || d.wicket == 0F) // сначала закрывается калитка
            d.leaf = Mth.approach(d.leaf, s.getValue(GarageDoorBlock.OPEN) ? 1F : 0F, 0.05F / (1F + 0.6F * gateRust));
    }

    public float leaf(float partial) {
        return Mth.lerp(partial, leafOld, leaf);
    }

    public float wicket(float partial) {
        return Mth.lerp(partial, wicketOld, wicket);
    }

    public float bolt(float partial) {
        return Mth.lerp(partial, boltOld, bolt);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(6);
    }
}
