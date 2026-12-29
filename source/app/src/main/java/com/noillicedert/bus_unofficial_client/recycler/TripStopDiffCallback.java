package com.noillicedert.bus_unofficial_client.recycler;

import androidx.recyclerview.widget.DiffUtil;
import com.noillicedert.bus_unofficial_client.WamTripStops;
import java.util.List;

/**
 * Сравнение списка следующих остановок рейса.
 *
 * Строка зависит не только от самой остановки, но и от её номера в списке
 * («Следующая», «Остановка N из M», «Конечная»), поэтому изменение позиции
 * или общего числа строк требует повторной привязки.
 */
final class TripStopDiffCallback extends DiffUtil.Callback {
    private final List<WamTripStops.Stop> oldStops;
    private final List<WamTripStops.Stop> newStops;

    TripStopDiffCallback(List<WamTripStops.Stop> oldStops,
                        List<WamTripStops.Stop> newStops) {
        this.oldStops = oldStops;
        this.newStops = newStops;
    }

    @Override
    public int getOldListSize() {
        return this.oldStops.size();
    }

    @Override
    public int getNewListSize() {
        return this.newStops.size();
    }

    @Override
    public boolean areItemsTheSame(int oldPosition, int newPosition) {
        WamTripStops.Stop oldStop = this.oldStops.get(oldPosition);
        WamTripStops.Stop newStop = this.newStops.get(newPosition);
        return oldStop.sourceIndex == newStop.sourceIndex
                && oldStop.name.equals(newStop.name)
                && oldStop.description.equals(newStop.description);
    }

    @Override
    public boolean areContentsTheSame(int oldPosition, int newPosition) {
        WamTripStops.Stop oldStop = this.oldStops.get(oldPosition);
        WamTripStops.Stop newStop = this.newStops.get(newPosition);
        return oldPosition == newPosition
                && this.oldStops.size() == this.newStops.size()
                && oldStop.arrtSeconds == newStop.arrtSeconds
                && oldStop.name.equals(newStop.name)
                && oldStop.description.equals(newStop.description);
    }
}
