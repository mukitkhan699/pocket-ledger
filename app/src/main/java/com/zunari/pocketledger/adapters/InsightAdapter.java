package com.zunari.pocketledger.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.models.ExploreItem;

import java.util.ArrayList;
import java.util.List;

public class InsightAdapter extends RecyclerView.Adapter<InsightAdapter.Holder> {

    public interface Listener {
        void onInsightClick(ExploreItem item);
    }

    private final List<ExploreItem> items = new ArrayList<>();
    private final Listener listener;

    public InsightAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<ExploreItem> insights) {
        items.clear();
        if (insights != null) {
            items.addAll(insights);
        }
        notifyDataSetChanged();
    }

    public void clear() {
        items.clear();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_explore_insight, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ExploreItem item = items.get(position);
        holder.title.setText(item.title);
        holder.body.setText(item.body);
        holder.category.setText(item.category.substring(0, 1).toUpperCase()
                + item.category.substring(1));
        holder.icon.setImageResource(item.iconRes);
        int color = holder.itemView.getContext().getColor(item.colorRes);
        holder.icon.setColorFilter(color);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onInsightClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView title;
        TextView body;
        TextView category;

        Holder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.insightIcon);
            title = itemView.findViewById(R.id.insightTitle);
            body = itemView.findViewById(R.id.insightBody);
            category = itemView.findViewById(R.id.insightCategory);
        }
    }
}
