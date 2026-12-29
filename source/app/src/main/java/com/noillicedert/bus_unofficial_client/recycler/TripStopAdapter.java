package com.noillicedert.bus_unofficial_client.recycler;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.noillicedert.bus_unofficial_client.WamTripStops;
import com.noillicedert.bus_unofficial_client.databinding.ListItemTripStopBinding;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Список оставшихся остановок выбранного рейса. Каждая строка — один
 * доступный для TalkBack элемент с полным описанием.
 */
public class TripStopAdapter extends RecyclerView.Adapter<TripStopAdapter.Holder> {
    private List<WamTripStops.Stop> stops = Collections.emptyList();

    public void setStops(List<WamTripStops.Stop> newStops) {
        List<WamTripStops.Stop> next = newStops == null
                ? Collections.<WamTripStops.Stop>emptyList()
                : new ArrayList<>(newStops);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(
                new TripStopDiffCallback(this.stops, next));
        this.stops = next;
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ListItemTripStopBinding binding = ListItemTripStopBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        WamTripStops.Stop stop = this.stops.get(position);
        int count = this.stops.size();
        holder.binding.tripStopName.setText(stop.name);
        holder.binding.tripStopMeta.setText(WamTripStops.rowLabel(position, count) + " · "
                + WamTripStops.arrivalText(stop.arrtSeconds));
        holder.itemView.setContentDescription(
                WamTripStops.rowDescription(position, count, stop));
    }

    @Override
    public int getItemCount() {
        return this.stops.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ListItemTripStopBinding binding;

        Holder(ListItemTripStopBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
