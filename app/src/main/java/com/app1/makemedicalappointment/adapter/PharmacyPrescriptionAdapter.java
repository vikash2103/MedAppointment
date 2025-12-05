package com.app1.makemedicalappointment.adapter;

import android.text.SpannableString;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PharmacyPrescriptionAdapter extends RecyclerView.Adapter<PharmacyPrescriptionAdapter.ViewHolder> {

    public interface OnPrescriptionClickListener {
        void onPrescriptionClick(PrescriptionModel prescription);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(PrescriptionModel prescription);
    }

    private final List<PrescriptionModel> prescriptions = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
    private OnPrescriptionClickListener listener;
    private OnDeleteClickListener deleteListener;

    public void setOnPrescriptionClickListener(OnPrescriptionClickListener listener) {
        this.listener = listener;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void submitList(List<PrescriptionModel> list) {
        prescriptions.clear();
        if (list != null) prescriptions.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pharmacy_prescription, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PrescriptionModel prescription = prescriptions.get(position);
        
        holder.tvPatientName.setText(prescription.patientName != null ? prescription.patientName : "Unknown");
        String doctorName = "Dr. " + (prescription.doctorName != null ? prescription.doctorName : "Unknown");
        SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(holder.itemView.getContext(), doctorName);
        holder.tvDoctorName.setText(formattedName);
        // TextView should render ImageSpan automatically
        holder.tvReason.setText(prescription.reason != null ? prescription.reason : "Not specified");
        holder.tvIssuedDate.setText("Issued: " + dateFormat.format(new Date(prescription.issuedAt)));
        
        // Build medications text
        StringBuilder medsText = new StringBuilder();
        if (prescription.medications != null && !prescription.medications.isEmpty()) {
            for (PrescriptionModel.Medication med : prescription.medications) {
                if (medsText.length() > 0) medsText.append("\n");
                medsText.append("• ").append(med.name);
                if (med.dosage != null && !med.dosage.isEmpty()) {
                    medsText.append(" - ").append(med.dosage);
                }
                if (med.duration != null && !med.duration.isEmpty()) {
                    medsText.append(" (").append(med.duration).append(")");
                }
            }
        } else {
            medsText.append("No medications");
        }
        holder.tvMedications.setText(medsText.toString());
        
        String status = prescription.status != null ? prescription.status : "PENDING";

        // For updated (second) prescriptions that are not yet fulfilled, show a clearer label
        String statusLabel = status;
        if (prescription.updated && !"FULFILLED".equalsIgnoreCase(status)) {
            statusLabel = "UPDATED";
        }
        holder.tvStatus.setText(statusLabel.toUpperCase(Locale.getDefault()));
        
        int background = "FULFILLED".equalsIgnoreCase(status)
                ? R.drawable.bg_status_fulfilled
                : R.drawable.bg_status_pending;
        holder.tvStatus.setBackgroundResource(background);

        // Delete button - only active when a delete listener is provided
        if (holder.btnDelete != null) {
            if (deleteListener != null) {
                holder.btnDelete.setVisibility(View.VISIBLE);
                holder.btnDelete.setOnClickListener(v -> deleteListener.onDeleteClick(prescription));
            } else {
                holder.btnDelete.setVisibility(View.GONE);
                holder.btnDelete.setOnClickListener(null);
            }
        }

        // Set click listener for viewing details
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPrescriptionClick(prescription);
            }
        });
    }

    @Override
    public int getItemCount() {
        return prescriptions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvPatientName, tvDoctorName, tvReason, tvIssuedDate, tvMedications, tvStatus;
        android.widget.ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPatientName = itemView.findViewById(R.id.tvPatientName);
            tvDoctorName = itemView.findViewById(R.id.tvDoctorName);
            tvReason = itemView.findViewById(R.id.tvReason);
            tvIssuedDate = itemView.findViewById(R.id.tvIssuedDate);
            tvMedications = itemView.findViewById(R.id.tvMedications);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}

