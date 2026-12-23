package com.pocketledger.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.pocketledger.R;
import com.pocketledger.activities.CategoriesActivity;
import com.pocketledger.activities.LoansActivity;

public class ToolsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_tools, container, false);

        view.findViewById(R.id.categoriesRow).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CategoriesActivity.class)));
        view.findViewById(R.id.loansRow).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LoansActivity.class)));

        return view;
    }
}
