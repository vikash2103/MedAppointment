package com.app1.makemedicalappointment.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app1.makemedicalappointment.R;

import java.util.List;

public class SpecialistSpinnerAdapter extends ArrayAdapter<SpecialistSpinnerAdapter.SpecialistItem> {

    public static class SpecialistItem {
        public String name;
        public String description;
        public String category;

        public SpecialistItem(String name, String description, String category) {
            this.name = name;
            this.description = description;
            this.category = category;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public SpecialistSpinnerAdapter(@NonNull Context context, @NonNull List<SpecialistItem> items) {
        super(context, R.layout.item_specialist_spinner, items);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return createView(position, convertView, parent, false);
    }

    @Override
    public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        return createView(position, convertView, parent, true);
    }

    private View createView(int position, @Nullable View convertView, @NonNull ViewGroup parent, boolean isDropdown) {
        View view = convertView;
        if (view == null) {
            LayoutInflater inflater = LayoutInflater.from(getContext());
            view = inflater.inflate(
                isDropdown ? R.layout.item_specialist_spinner_dropdown : R.layout.item_specialist_spinner,
                parent, false
            );
        }

        SpecialistItem item = getItem(position);
        if (item != null) {
            TextView tvName = view.findViewById(R.id.tvSpecialistName);
            TextView tvDescription = view.findViewById(R.id.tvSpecialistDescription);
            TextView tvCategory = view.findViewById(R.id.tvSpecialistCategory);

            if (tvName != null) {
                tvName.setText(item.name);
            }
            if (tvDescription != null) {
                tvDescription.setText(item.description);
                // Hide description in collapsed view, show in dropdown
                tvDescription.setVisibility(isDropdown ? View.VISIBLE : View.GONE);
            }
            if (tvCategory != null) {
                tvCategory.setText(item.category);
                // Hide category in collapsed view, show in dropdown
                tvCategory.setVisibility(isDropdown ? View.VISIBLE : View.GONE);
            }
        }

        return view;
    }
}

