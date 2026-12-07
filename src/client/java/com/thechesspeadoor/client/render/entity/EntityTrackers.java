package com.thechesspeadoor.client.render.entity;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;

/**
 * Per-entity renderer memory (smoothing, "ticks since X" anchors) that survives frames but never leaks into
 * a <em>different</em> client entity object.
 *
 * <p>Why not a plain {@code WeakHashMap<Entity, T>}: {@link Entity#equals} / {@link Entity#hashCode} compare the
 * network id only. When the server re-sends an entity (the player died and respawned, left and re-entered
 * tracking range, the chunk reloaded) the client creates a NEW object with the SAME id whose {@code tickCount}
 * restarts at 0, while the old map entry (keyed by the still-referenced old object) is found by id equality.
 * Anchors such as {@code landTick} then lie in the future ({@code tickCount - landTick} hugely negative) and
 * {@code exp(-k / 4)} overflows to Infinity: the model received infinite/NaN scales and rendered as garbled
 * geometry until the next landing reset the anchor (ARCHITECTURE.md section 38, the copper bishop miner after
 * it killed the player).
 *
 * <p>Here a slot is reused only for the very same object and while its {@code tickCount} never goes backwards;
 * anything else gets a fresh value from the factory.
 */
public final class EntityTrackers<E extends Entity, T> {
    private final Map<E, Slot<T>> slots = new WeakHashMap<>();

    public T get(E entity, Function<E, T> factory) {
        Slot<T> slot = this.slots.get(entity);
        if (slot == null || slot.owner.get() != entity || entity.tickCount < slot.lastTick) {
            slot = new Slot<>(new WeakReference<>(entity), factory.apply(entity));
            // remove first: put() on an id-equal key would keep the OLD key object (and its weak lifetime)
            this.slots.remove(entity);
            this.slots.put(entity, slot);
        }
        slot.lastTick = entity.tickCount;
        return slot.value;
    }

    private static final class Slot<T> {
        final WeakReference<Entity> owner;
        final T value;
        int lastTick;

        Slot(WeakReference<Entity> owner, T value) {
            this.owner = owner;
            this.value = value;
        }
    }
}
