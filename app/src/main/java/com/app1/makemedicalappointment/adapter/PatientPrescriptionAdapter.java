package com.app1.makemedicalappointment.adapter;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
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

public class PatientPrescriptionAdapter extends RecyclerView.Adapter<PatientPrescriptionAdapter.ViewHolder> {

    public interface OnDeleteClickListener {
        void onDeleteClick(PrescriptionModel prescription);
    }
    
    public interface OnPrescriptionClickListener {
        void onPrescriptionClick(PrescriptionModel prescription);
    }

    private final List<PrescriptionModel> prescriptions = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
    private OnDeleteClickListener deleteListener;
    private OnPrescriptionClickListener clickListener;

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }
    
    public void setOnPrescriptionClickListener(OnPrescriptionClickListener listener) {
        this.clickListener = listener;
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
                .inflate(R.layout.item_patient_prescription, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PrescriptionModel prescription = prescriptions.get(position);
        // Format doctor name: remove Mr./Mrs. if present, add Dr. prefix, keep (Specialist) if present
        String doctorName = prescription.doctorName != null ? prescription.doctorName : "Doctor";
        if (!doctorName.startsWith("Dr.") && !doctorName.startsWith("Dr ")) {
            // Remove Mr./Mrs. prefix if present
            if (doctorName.startsWith("Mr. ")) {
                doctorName = doctorName.substring(4);
            } else if (doctorName.startsWith("Mrs. ")) {
                doctorName = doctorName.substring(5);
            }
            doctorName = "Dr. " + doctorName;
        }
        // Format with verified badge - ALWAYS add badge
        SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(holder.itemView.getContext(), doctorName);
        holder.tvDoctorName.setText(formattedName);
        // TextView should render ImageSpan automatically
        holder.tvIssuedDate.setText("Issued on " + dateFormat.format(new Date(prescription.issuedAt)));

        // Build medications text with name, dosage, and duration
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
        holder.tvStatus.setText(status.toUpperCase(Locale.getDefault()));

        int background = "FULFILLED".equalsIgnoreCase(status)
                ? R.drawable.bg_status_fulfilled
                : R.drawable.bg_status_pending;
        holder.tvStatus.setBackgroundResource(background);

        // Show pharmacy address for FULFILLED prescriptions only
        if (holder.tvPharmacyAddress != null) {
            if ("FULFILLED".equalsIgnoreCase(status) && prescription.pharmacyAddress != null && !prescription.pharmacyAddress.isEmpty()) {
                // Create SpannableString with "Pharmacy Address:" in black and address in orange
                String label = "Pharmacy Address: ";
                String fullText = label + prescription.pharmacyAddress;
                SpannableString spannable = new SpannableString(fullText);
                // Make "Pharmacy Address:" black
                spannable.setSpan(new ForegroundColorSpan(Color.parseColor("#222222")), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                // Make address orange
                spannable.setSpan(new ForegroundColorSpan(holder.itemView.getContext().getResources().getColor(R.color.ml_orange_600)), label.length(), fullText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                holder.tvPharmacyAddress.setText(spannable);
                holder.tvPharmacyAddress.setVisibility(View.VISIBLE);
                // Make address clickable to open in maps
                holder.tvPharmacyAddress.setOnClickListener(v -> {
                    String address = prescription.pharmacyAddress;
                    Uri mapUri = Uri.parse("geo:0,0?q=" + Uri.encode(address));
                    Intent mapIntent = new Intent(Intent.ACTION_VIEW, mapUri);
                    mapIntent.setPackage("com.google.android.apps.maps");
                    if (mapIntent.resolveActivity(v.getContext().getPackageManager()) != null) {
                        v.getContext().startActivity(mapIntent);
                    } else {
                        // Fallback to any map app
                        Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, mapUri);
                        v.getContext().startActivity(fallbackIntent);
                    }
                });
            } else {
                holder.tvPharmacyAddress.setVisibility(View.GONE);
            }
        }

        // Item click listener - show details dialog
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onPrescriptionClick(prescription);
            }
        });
        
        // Delete button click listener
        if (holder.btnDelete != null) {
            holder.btnDelete.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeleteClick(prescription);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return prescriptions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDoctorName, tvIssuedDate, tvStatus, tvMedications, tvPharmacyAddress;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDoctorName = itemView.findViewById(R.id.tvPrescriptionDoctor);
            tvIssuedDate = itemView.findViewById(R.id.tvPrescriptionDate);
            tvStatus = itemView.findViewById(R.id.tvPrescriptionStatus);
            tvMedications = itemView.findViewById(R.id.tvMedications);
            tvPharmacyAddress = itemView.findViewById(R.id.tvPharmacyAddress);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}

