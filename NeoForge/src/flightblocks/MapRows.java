package flightblocks;

import java.util.*;
import java.util.function.ToIntFunction;

/** Read-only map rows. A snapshot never becomes an interactive world entity. */
record MapRows<T>(List<T> remoteOwn, List<T> foreign) {
    static <T> MapRows<T> merge(List<T> snapshot, Set<Integer> localOwn, List<T> localForeign,
                               ToIntFunction<T> id, ToIntFunction<T> kind, Comparator<T> order) {
        Map<Integer,T> own = new LinkedHashMap<>(), other = new LinkedHashMap<>();
        for (T dot : snapshot) {
            int key = id.applyAsInt(dot), type = kind.applyAsInt(dot);
            if (type == 0 || localOwn.contains(key)) continue;
            if (type < 0) own.put(key, dot);
            else other.put(key, dot);
        }
        for (T dot : localForeign) {
            int key = id.applyAsInt(dot);
            if (!localOwn.contains(key)) other.put(key, dot);
        }
        other.keySet().removeAll(own.keySet());
        return new MapRows<>(own.values().stream().sorted(order).toList(),
                             other.values().stream().sorted(order).toList());
    }
}
