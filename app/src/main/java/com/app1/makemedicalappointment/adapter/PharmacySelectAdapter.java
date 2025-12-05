package com.app1.makemedicalappointment.adapter;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.app1.makemedicalappointment.model.PharmacyModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;

import java.util.ArrayList;
import java.util.List;

public class PharmacySelectAdapter extends RecyclerView.Adapter<PharmacySelectAdapter.ViewHolder> {

    public interface OnPharmacyClickListener {
        void onPharmacySelected(PharmacyModel pharmacy);
    }

    public interface OnAddressClickListener {
        void onAddressClick(String address);
    }

    private final List<PharmacyModel> pharmacies = new ArrayList<>();
    private OnPharmacyClickListener listener;
    private OnAddressClickListener addressListener;

    public void setOnPharmacyClickListener(OnPharmacyClickListener listener) {
        this.listener = listener;
    }

    public void setOnAddressClickListener(OnAddressClickListener listener) {
        this.addressListener = listener;
    }

    public void submitList(List<PharmacyModel> list) {
        pharmacies.clear();
        if (list != null) pharmacies.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pharmacy_select, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PharmacyModel pharmacy = pharmacies.get(position);
        
        // Format pharmacy name with verified badge
        String pharmacyName = pharmacy.name != null ? pharmacy.name : pharmacy.email;
        SpannableString formattedName = DoctorNameFormatter.formatPharmacyNameWithBadge(
                holder.itemView.getContext(), pharmacyName);
        holder.tvName.setText(formattedName);
        
        // Set address
        String address = pharmacy.address != null ? pharmacy.address : "Address not available";
        holder.tvAddress.setText(address);
        
        // Make address clickable (blue color, underlined)
        SpannableString addressSpannable = new SpannableString(address);
        addressSpannable.setSpan(new ForegroundColorSpan(
                holder.itemView.getContext().getResources().getColor(R.color.ml_orange_600, null)),
                0, address.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        holder.tvAddress.setText(addressSpannable);

        // Click on address opens maps
        holder.tvAddress.setOnClickListener(v -> {
            if (addressListener != null && pharmacy.address != null) {
                addressListener.onAddressClick(pharmacy.address);
            }
        });

        // Click on item selects pharmacy
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPharmacySelected(pharmacy);
            }
        });
    }

    @Override
    public int getItemCount() {
        return pharmacies.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvAddress;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvPharmacyName);
            tvAddress = itemView.findViewById(R.id.tvPharmacyAddress);
        }
    }
}

