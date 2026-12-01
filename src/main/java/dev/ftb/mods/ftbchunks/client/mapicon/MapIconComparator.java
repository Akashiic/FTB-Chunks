package dev.ftb.mods.ftbchunks.client.mapicon;

import java.util.Comparator;

import dev.ftb.mods.ftbchunks.api.client.icon.MapIcon;
import dev.ftb.mods.ftblibrary.modern.world.phys.Vec3;

public record MapIconComparator(Vec3 pos, float delta) implements Comparator<MapIcon> {

    @Override
    public int compare(MapIcon o1, MapIcon o2) {
        int i = Integer.compare(o1.getPriority(), o2.getPriority());
        return i == 0 ? Double.compare(
            o2.getPos(delta)
                .distanceToSqr(pos),
            o1.getPos(delta)
                .distanceToSqr(pos))
            : i;
    }
}
