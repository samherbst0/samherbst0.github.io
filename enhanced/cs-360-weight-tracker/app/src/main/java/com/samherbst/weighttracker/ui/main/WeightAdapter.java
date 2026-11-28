package com.samherbst.weighttracker.ui.main;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.samherbst.weighttracker.R;
import com.samherbst.weighttracker.data.WeightEntry;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Shows weight entries in the main screen's list.
 *
 * <p>Now a {@link ListAdapter}: when the list changes, DiffUtil works out which rows were
 * added or removed (on a background thread) and updates only those, with animation. The
 * original called {@code notifyDataSetChanged()}, which redraws every row.
 */
public class WeightAdapter extends ListAdapter<WeightEntry, WeightAdapter.WeightViewHolder> {

    /** Receives delete taps; implemented by {@link MainActivity}. */
    public interface OnItemClickListener {
        void onDeleteClick(WeightEntry entry);
    }

    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US);

    private static final DiffUtil.ItemCallback<WeightEntry> DIFF =
            new DiffUtil.ItemCallback<WeightEntry>() {
                @Override
                public boolean areItemsTheSame(@NonNull WeightEntry a, @NonNull WeightEntry b) {
                    return a.getId() == b.getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull WeightEntry a, @NonNull WeightEntry b) {
                    return a.equals(b);
                }
            };

    private final OnItemClickListener listener;

    public WeightAdapter(OnItemClickListener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public WeightViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.weight_item, parent, false);
        return new WeightViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WeightViewHolder holder, int position) {
        WeightEntry entry = getItem(position);
        holder.dateText.setText(DISPLAY_DATE.format(entry.getDate()));
        holder.weightText.setText(String.format(Locale.US, "%.1f", entry.getWeight()));
        holder.deleteButton.setOnClickListener(v -> listener.onDeleteClick(entry));
    }

    static class WeightViewHolder extends RecyclerView.ViewHolder {
        final TextView dateText;
        final TextView weightText;
        final ImageButton deleteButton;

        WeightViewHolder(@NonNull View itemView) {
            super(itemView);
            dateText = itemView.findViewById(R.id.dateText);
            weightText = itemView.findViewById(R.id.weightText);
            deleteButton = itemView.findViewById(R.id.deleteButton);
        }
    }
}
