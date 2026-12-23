package com.zunari.pocketledger.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.database.NewsDatabaseHelper;
import com.zunari.pocketledger.repositories.ArticleRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.workers.NewsScheduler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Bottom sheet that lets the user enable or disable news publishers. Only
 * enabled publishers are fetched during refresh. Changes are persisted
 * locally in SQLite and trigger an immediate background refresh when a
 * publisher is enabled.
 */
public class PublisherPickerSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onPublishersChanged();
    }

    private ArticleRepository repository;
    private PublisherAdapter adapter;
    private EditText searchInput;
    private TextView countLabel;
    private TextView emptyLabel;
    private Listener listener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.sheet_publishers, container, false);
        repository = ArticleRepository.get(requireContext());
        searchInput = view.findViewById(R.id.publisherSearchInput);
        countLabel = view.findViewById(R.id.publisherCount);
        emptyLabel = view.findViewById(R.id.publisherSearchEmpty);

        RecyclerView list = view.findViewById(R.id.publisherList);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PublisherAdapter();
        list.setAdapter(adapter);

        view.findViewById(R.id.publishersDoneButton).setOnClickListener(v -> dismiss());

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        loadSources();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            BottomSheetDialog dialog = (BottomSheetDialog) getDialog();
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        Fragment parent = getParentFragment();
        if (parent instanceof Listener) {
            listener = (Listener) parent;
        }
    }

    private void loadSources() {
        AppExecutors.io().execute(() -> {
            List<NewsDatabaseHelper.Source> sources = repository.getSources();
            sources.sort(Comparator.comparing(
                    source -> source.name == null ? "" : source.name,
                    String.CASE_INSENSITIVE_ORDER));
            AppExecutors.main(() -> {
                if (!isAdded() || adapter == null) {
                    return;
                }
                adapter.setItems(sources);
                updateCount();
            });
        });
    }

    private void updateCount() {
        if (adapter == null || countLabel == null) {
            return;
        }
        countLabel.setText(getString(R.string.publishers_enabled_count, adapter.enabledCount()));
    }

    private void onPublisherToggled(NewsDatabaseHelper.Source source, boolean enabled) {
        source.enabled = enabled;
        updateCount();
        String sourceId = source.id;
        Context appContext = requireContext().getApplicationContext();
        AppExecutors.single().execute(() -> {
            repository.setSourceEnabled(sourceId, enabled);
            if (enabled) {
                NewsScheduler.refreshNow(appContext);
            }
            AppExecutors.main(() -> {
                if (listener != null) {
                    listener.onPublishersChanged();
                }
            });
        });
    }

    private class PublisherAdapter extends RecyclerView.Adapter<PublisherHolder> {
        private final List<NewsDatabaseHelper.Source> all = new ArrayList<>();
        private final List<NewsDatabaseHelper.Source> visible = new ArrayList<>();

        void setItems(List<NewsDatabaseHelper.Source> sources) {
            all.clear();
            all.addAll(sources);
            String query = searchInput != null && searchInput.getText() != null
                    ? searchInput.getText().toString()
                    : "";
            filter(query);
        }

        void filter(String query) {
            String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            List<NewsDatabaseHelper.Source> next = new ArrayList<>();
            for (NewsDatabaseHelper.Source source : all) {
                if (needle.isEmpty() || matches(source, needle)) {
                    next.add(source);
                }
            }
            int oldSize = visible.size();
            visible.clear();
            if (oldSize > 0) {
                notifyItemRangeRemoved(0, oldSize);
            }
            visible.addAll(next);
            if (!next.isEmpty()) {
                notifyItemRangeInserted(0, next.size());
            }
            if (emptyLabel != null) {
                emptyLabel.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
            }
            updateCount();
        }

        int enabledCount() {
            int count = 0;
            for (NewsDatabaseHelper.Source source : all) {
                if (source.enabled) {
                    count++;
                }
            }
            return count;
        }

        private boolean matches(NewsDatabaseHelper.Source source, String needle) {
            return contains(source.name, needle)
                    || contains(source.language, needle)
                    || contains(source.category, needle);
        }

        private boolean contains(String value, String needle) {
            return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
        }

        @NonNull
        @Override
        public PublisherHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View row = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_publisher, parent, false);
            return new PublisherHolder(row);
        }

        @Override
        public void onBindViewHolder(@NonNull PublisherHolder holder, int position) {
            NewsDatabaseHelper.Source source = visible.get(position);
            holder.name.setText(source.name);

            String language = source.language == null
                    ? "" : source.language.toUpperCase(Locale.ROOT);
            String category = source.category == null ? "" : source.category;
            if (language.isEmpty()) {
                holder.meta.setText(category);
            } else if (category.isEmpty()) {
                holder.meta.setText(language);
            } else {
                holder.meta.setText(getString(
                        R.string.publisher_meta_format, language, category));
            }

            holder.toggle.setOnCheckedChangeListener(null);
            holder.toggle.setChecked(source.enabled);
            holder.toggle.setContentDescription(source.name);
            holder.toggle.setOnCheckedChangeListener((buttonView, checked) ->
                    onPublisherToggled(source, checked));
            holder.row.setOnClickListener(v ->
                    holder.toggle.setChecked(!holder.toggle.isChecked()));
        }

        @Override
        public int getItemCount() {
            return visible.size();
        }
    }

    static class PublisherHolder extends RecyclerView.ViewHolder {
        final View row;
        final TextView name;
        final TextView meta;
        final SwitchMaterial toggle;

        PublisherHolder(@NonNull View itemView) {
            super(itemView);
            row = itemView.findViewById(R.id.publisherRowRoot);
            name = itemView.findViewById(R.id.publisherName);
            meta = itemView.findViewById(R.id.publisherMeta);
            toggle = itemView.findViewById(R.id.publisherToggle);
        }
    }
}
