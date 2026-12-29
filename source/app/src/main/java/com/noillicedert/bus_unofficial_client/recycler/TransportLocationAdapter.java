package com.noillicedert.bus_unofficial_client.recycler;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.noillicedert.bus_unofficial_client.WamRowA11y;
import com.noillicedert.bus_unofficial_client.databinding.ListItemTransportLocationBinding;
import com.noillicedert.bus_unofficial_client.entities.NewStop;
import com.noillicedert.bus_unofficial_client.entities.StopId;
import com.noillicedert.bus_unofficial_client.entities.TransportInfo;import com.noillicedert.bus_unofficial_client.entities.TransportLocation.DownloadElement;
import com.noillicedert.bus_unofficial_client.entities.TransportLocation.ForecastDownloadElement;
import com.noillicedert.bus_unofficial_client.entities.TransportLocation.ForecastElement;
import com.noillicedert.bus_unofficial_client.entities.TransportLocation.TransportLocationArray;
import com.noillicedert.bus_unofficial_client.entities.TransportLocation.TransportLocationElement;
import com.noillicedert.bus_unofficial_client.recycler.TransportLocationAdapter;
import java.util.Iterator;
import java.util.TreeMap;
/* loaded from: classes.dex */
public class TransportLocationAdapter extends RecyclerView.Adapter<TransportLocationAdapter.ViewHolder> {
    private ViewHolder.RecyclerItemClicks mClicks;
    private TransportLocationArray mData;

    public TransportLocationAdapter(TransportLocationArray transportLocationArray, ViewHolder.RecyclerItemClicks recyclerItemClicks) {
        this.mData = transportLocationArray;
        this.mClicks = recyclerItemClicks;
        setHasStableIds(true);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public long getItemId(int i) {
        TransportLocationElement element = this.mData.getElement(i);
        if (element.getType() == 1) {
            return stopId(((ForecastElement) element).getStop().getStopId());
        }
        if (element.getType() == 3) {
            return stopId(((ForecastDownloadElement) element).getForecastElement().getStop().getStopId());
        }
        if (element.getType() == 2) {
            return 0x200000000L ^ ((DownloadElement) element).getStopName().hashCode();
        }
        return RecyclerView.NO_ID;
    }

    private static long stopId(StopId stopId) {
        return (((long) stopId.getIntType()) << 32) ^ (stopId.getId() & 0xffffffffL);
    }

    public void forecastLoaded(String str, TreeMap<Integer, NewStop> treeMap) {
        TransportLocationArray copy = this.mData.copy();
        copy.addForecastToList(str, treeMap);
        changeDataSet(copy);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public ViewHolder onCreateViewHolder(ViewGroup viewGroup, int i) {
        ListItemTransportLocationBinding binding = ListItemTransportLocationBinding.inflate(
                LayoutInflater.from(viewGroup.getContext()), viewGroup, false);
        return new ViewHolder(binding, this.mClicks);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public void onBindViewHolder(ViewHolder viewHolder, int i) {
        TransportLocationElement element = this.mData.getElement(i);
        if (element.getType() == 2) {
            bindDownloadElementInfo(viewHolder, (DownloadElement) element);
            viewHolder.binding.vehStr.setVisibility(android.view.View.GONE);
            viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
        } else if (element.getType() == 1) {
            bindForecastElementInfo(viewHolder, null, (ForecastElement) element);
            viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
            viewHolder.binding.imageButton.setVisibility(android.view.View.INVISIBLE);
            viewHolder.binding.vehStr.setVisibility(android.view.View.VISIBLE);
        } else if (element.getType() == 3) {
            ForecastDownloadElement forecastDownloadElement = (ForecastDownloadElement) element;
            DownloadElement downloadElement = forecastDownloadElement.getDownloadElement();
            ForecastElement forecastElement = forecastDownloadElement.getForecastElement();
            bindDownloadElementInfo(viewHolder, downloadElement);
            bindForecastElementInfo(viewHolder, downloadElement, forecastElement);
            viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
            viewHolder.binding.vehStr.setVisibility(android.view.View.VISIBLE);
        }
        WamRowA11y.apply(viewHolder.itemView);
    }

    private void bindForecastElementInfo(ViewHolder viewHolder, DownloadElement downloadElement, ForecastElement forecastElement) {
        NewStop stop = forecastElement.getStop();
        StringBuilder sb = new StringBuilder();
        StringBuilder sb2 = new StringBuilder();
        if (downloadElement != null) {
            sb.append(downloadElement.getGosNums());
            sb.append("\n");
            sb2.append("Сейчас\n");
        }
        Iterator<TransportInfo> it = forecastElement.getTransportsInfo().iterator();
        while (it.hasNext()) {
            TransportInfo next = it.next();
            sb.append(next.gosNum);
            sb.append('\n');
            sb2.append("Через ");
            sb2.append(next.time);
            sb2.append(" мин.\n");
        }
        viewHolder.stopId = stop.getStopId();
        viewHolder.binding.stopName.setText(stop.getName());
        viewHolder.binding.stopDescription.setText(stop.getDescr());
        viewHolder.binding.stopGosNum.setText(sb.toString().trim());
        viewHolder.binding.stopTime.setText(sb2.toString().trim());
    }

    private void bindDownloadElementInfo(ViewHolder viewHolder, DownloadElement downloadElement) {
        viewHolder.binding.stopName.setText(downloadElement.getStopName());
        viewHolder.vehId = downloadElement.getVehicleId(0);
        viewHolder.binding.stopDescription.setText(downloadElement.getGosNums());
        viewHolder.stopId = null;
        if (downloadElement.isLoaded()) {
            viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
            viewHolder.binding.imageButton.setVisibility(android.view.View.INVISIBLE);
            viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
            return;
        }
        viewHolder.binding.imageButton.setVisibility(android.view.View.VISIBLE);
        viewHolder.binding.progressBar.setVisibility(android.view.View.INVISIBLE);
    }

    @Override // androidx.recyclerview.widget.RecyclerView.Adapter
    public int getItemCount() {
        return this.mData.size();
    }

    public void changeDataSet(TransportLocationArray transportLocationArray) {
        DiffUtil.DiffResult calculateDiff = DiffUtil.calculateDiff(new RouteForecastDiffCallback(this.mData, transportLocationArray));
        this.mData = transportLocationArray;
        calculateDiff.dispatchUpdatesTo(this);
    }

    /* loaded from: classes.dex */
    public static class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        final ListItemTransportLocationBinding binding;
        RecyclerItemClicks mClicks;
        StopId stopId;
        String vehId;

        /* loaded from: classes.dex */
        public interface RecyclerItemClicks {
            void onDownloadButtonClicked(String str);

            void onItemClick(StopId stopId);
        }

        public ViewHolder(ListItemTransportLocationBinding binding, RecyclerItemClicks recyclerItemClicks) {
            super(binding.getRoot());
            this.binding = binding;
            this.binding.imageButton.setContentDescription("Показать прогноз");
            this.mClicks = recyclerItemClicks;
            this.binding.imageButton.setOnClickListener(new View.OnClickListener() {
                @Override // android.view.View.OnClickListener
                public final void onClick(View view2) {
                    ViewHolder.this.binding.imageButton.setVisibility(View.INVISIBLE);
                    ViewHolder.this.binding.progressBar.setVisibility(View.VISIBLE);
                    ViewHolder.this.mClicks.onDownloadButtonClicked(ViewHolder.this.vehId);
                }
            });
            binding.getRoot().setOnClickListener(this);
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View view) {
            if (this.stopId != null) {
                this.mClicks.onItemClick(this.stopId);
            }
        }
    }
}
