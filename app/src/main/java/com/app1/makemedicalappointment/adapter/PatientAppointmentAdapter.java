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
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PatientAppointmentAdapter extends RecyclerView.Adapter<PatientAppointmentAdapter.ViewHolder> {

    public interface OnDeleteClickListener {
        void onDeleteClick(AppointmentModel appointment);
    }

    private final List<AppointmentModel> appointments = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
    private OnDeleteClickListener deleteListener;

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void submitList(List<AppointmentModel> list) {
        appointments.clear();
        if (list != null) {
            appointments.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_patient_appointment, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppointmentModel appointment = appointments.get(position);
        // Format doctor name: remove Mr./Mrs. if present, add Dr. prefix, keep (Specialist) if present
        String doctorName = appointment.doctorName != null ? appointment.doctorName : "Unknown Doctor";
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
        holder.tvAppointmentReason.setText(appointment.reason != null ? appointment.reason : "");

        long time = appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt;
        holder.tvAppointmentDate.setText(dateFormat.format(new Date(time)));

        String status = appointment.status != null ? appointment.status : "PENDING";
        holder.tvAppointmentStatus.setText(status.toUpperCase(Locale.getDefault()));

        int background;
        switch (status.toUpperCase(Locale.getDefault())) {
            case "APPROVED":
                background = R.drawable.bg_status_approved;
                break;
            case "CANCELLED":
                background = R.drawable.bg_status_cancelled;
                break;
            default:
                background = R.drawable.bg_status_pending;
                break;
        }
        holder.tvAppointmentStatus.setBackgroundResource(background);
        
        // Show deletion message if doctor deleted this appointment
        if (holder.tvDeletionMessage != null) {
            if (appointment.deletedByDoctor && appointment.deletionMessage != null && !appointment.deletionMessage.isEmpty()) {
                // Check if appointment time hasn't passed yet
                long appointmentTime = appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt;
                if (appointmentTime > System.currentTimeMillis()) {
                    holder.tvDeletionMessage.setText(appointment.deletionMessage);
                    holder.tvDeletionMessage.setVisibility(View.VISIBLE);
                    holder.tvDeletionMessage.setTextColor(Color.parseColor("#F44336")); // Red color
                } else {
                    holder.tvDeletionMessage.setVisibility(View.GONE);
                }
            } else {
                holder.tvDeletionMessage.setVisibility(View.GONE);
            }
        }
        
        // Show address for APPROVED appointments only
        if (holder.tvDoctorAddress != null) {
            if ("APPROVED".equalsIgnoreCase(status) && appointment.doctorAddress != null && !appointment.doctorAddress.isEmpty()) {
                // Create SpannableString with "Doctor Address:" in black and address in orange
                String label = "Doctor Address: ";
                String fullText = label + appointment.doctorAddress;
                SpannableString spannable = new SpannableString(fullText);
                // Make "Doctor Address:" black
                spannable.setSpan(new ForegroundColorSpan(Color.parseColor("#222222")), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                // Make address orange (already set in XML, but ensure it's applied)
                spannable.setSpan(new ForegroundColorSpan(holder.itemView.getContext().getResources().getColor(R.color.ml_orange_600)), label.length(), fullText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                holder.tvDoctorAddress.setText(spannable);
                holder.tvDoctorAddress.setVisibility(View.VISIBLE);
                // Make address clickable to open in maps
                holder.tvDoctorAddress.setOnClickListener(v -> {
                    String address = appointment.doctorAddress;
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
                holder.tvDoctorAddress.setVisibility(View.GONE);
            }
        }
        
        // Delete button click listener
        if (holder.btnDelete != null) {
            holder.btnDelete.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeleteClick(appointment);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return appointments.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDoctorName, tvAppointmentReason, tvAppointmentDate, tvAppointmentStatus, tvDoctorAddress, tvDeletionMessage;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDoctorName = itemView.findViewById(R.id.tvDoctorName);
            tvAppointmentReason = itemView.findViewById(R.id.tvAppointmentReason);
            tvAppointmentDate = itemView.findViewById(R.id.tvAppointmentDate);
            tvAppointmentStatus = itemView.findViewById(R.id.tvAppointmentStatus);
            tvDoctorAddress = itemView.findViewById(R.id.tvDoctorAddress);
            tvDeletionMessage = itemView.findViewById(R.id.tvDeletionMessage);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}

