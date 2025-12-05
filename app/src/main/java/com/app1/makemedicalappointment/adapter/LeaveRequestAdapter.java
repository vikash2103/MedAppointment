package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class LeaveRequestAdapter extends RecyclerView.Adapter<LeaveRequestAdapter.ViewHolder> {

    private List<Map<String, Object>> leaveRequests = new ArrayList<>();
    private OnLeaveActionListener listener;

    public interface OnLeaveActionListener {
        void onApprove(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData);
        void onDecline(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData);
        void onDelete(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData);
    }

    public void setOnLeaveActionListener(OnLeaveActionListener listener) {
        this.listener = listener;
    }

    public void setLeaveRequests(List<Map<String, Object>> requests) {
        this.leaveRequests = requests != null ? requests : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_leave_request, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> leaveData = leaveRequests.get(position);
        
        String doctorName = (String) leaveData.get("doctorName");
        String message = (String) leaveData.get("message");
        String reason = (String) leaveData.get("reason");
        String status = (String) leaveData.get("status");
        Object startTimeObj = leaveData.get("startTime");
        Object endTimeObj = leaveData.get("endTime");
        Object leaveDateObj = leaveData.get("leaveDate");
        
        // Set doctor name
        holder.tvDoctorName.setText(doctorName != null ? doctorName : "Unknown Doctor");
        
        // Load doctor profile picture
        String profileImageUrl = (String) leaveData.get("doctorProfileImageUrl");
        if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
            Glide.with(holder.itemView.getContext())
                    .load(profileImageUrl)
                    .placeholder(R.mipmap.ic_launcher_round)
                    .error(R.mipmap.ic_launcher_round)
                    .circleCrop()
                    .into(holder.ivDoctorProfile);
        } else {
            holder.ivDoctorProfile.setImageResource(R.mipmap.ic_launcher_round);
        }
        
        // Set doctor details (if available in leaveData)
        String specialization = (String) leaveData.get("doctorSpecialization");
        if (specialization != null && !specialization.isEmpty()) {
            holder.tvDoctorSpecialization.setText(specialization);
            holder.tvDoctorSpecialization.setVisibility(View.VISIBLE);
        } else {
            holder.tvDoctorSpecialization.setVisibility(View.GONE);
        }
        
        String address = (String) leaveData.get("doctorAddress");
        if (address != null && !address.isEmpty()) {
            holder.tvDoctorAddress.setText(address);
        } else {
            holder.tvDoctorAddress.setText("Address not available");
        }
        
        String email = (String) leaveData.get("doctorEmail");
        if (email != null && !email.isEmpty()) {
            holder.tvDoctorEmail.setText(email);
        } else {
            holder.tvDoctorEmail.setText("Email not available");
        }
        
        String phone = (String) leaveData.get("doctorPhone");
        if (phone != null && !phone.isEmpty()) {
            holder.tvDoctorPhone.setText(phone);
        } else {
            holder.tvDoctorPhone.setText("Phone not available");
        }
        
        // Format dates
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        String startDate = "N/A";
        String endDate = "N/A";
        
        if (startTimeObj instanceof Long) {
            startDate = sdf.format(new Date((Long) startTimeObj));
        } else if (startTimeObj instanceof Number) {
            startDate = sdf.format(new Date(((Number) startTimeObj).longValue()));
        }
        
        if (endTimeObj instanceof Long) {
            endDate = sdf.format(new Date((Long) endTimeObj));
        } else if (endTimeObj instanceof Number) {
            endDate = sdf.format(new Date(((Number) endTimeObj).longValue()));
        }
        
        // If single date (leaveDate), show that instead
        if (leaveDateObj != null) {
            long leaveDate = 0;
            if (leaveDateObj instanceof Long) {
                leaveDate = (Long) leaveDateObj;
            } else if (leaveDateObj instanceof Number) {
                leaveDate = ((Number) leaveDateObj).longValue();
            }
            if (leaveDate > 0) {
                holder.tvLeaveDates.setText(sdf.format(new Date(leaveDate)));
            } else {
                holder.tvLeaveDates.setText(startDate + " - " + endDate);
            }
        } else {
            holder.tvLeaveDates.setText(startDate + " - " + endDate);
        }
        
        // Set message/reason
        String displayMessage = message != null ? message : (reason != null ? reason : "No reason provided");
        holder.tvLeaveMessage.setText(displayMessage);
        
        // Set status
        holder.tvStatus.setText(status != null ? status.toUpperCase() : "PENDING");
        
        // Set status color
        if ("APPROVED".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.ml_green_600, null));
        } else if ("DECLINED".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(holder.itemView.getContext().getResources().getColor(android.R.color.holo_red_dark, null));
        } else {
            holder.tvStatus.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.ml_orange_600, null));
        }
        
        // Hide action buttons if not pending
        if (!"PENDING".equalsIgnoreCase(status) && !"pending".equalsIgnoreCase(status)) {
            holder.layoutActions.setVisibility(View.GONE);
        } else {
            holder.layoutActions.setVisibility(View.VISIBLE);
        }
        
        // Set click listeners
        String leaveId = (String) leaveData.get("leaveId");
        String doctorId = (String) leaveData.get("doctorId");
        
        holder.btnApprove.setOnClickListener(v -> {
            if (listener != null) {
                listener.onApprove(leaveId, doctorId, doctorName, leaveData);
            }
        });
        
        holder.btnDecline.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDecline(leaveId, doctorId, doctorName, leaveData);
            }
        });
        
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDelete(leaveId, doctorId, doctorName, leaveData);
            }
        });
    }

    @Override
    public int getItemCount() {
        return leaveRequests.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivDoctorProfile;
        TextView tvDoctorName;
        TextView tvDoctorSpecialization;
        TextView tvDoctorAddress;
        TextView tvDoctorEmail;
        TextView tvDoctorPhone;
        TextView tvLeaveDates;
        TextView tvLeaveMessage;
        TextView tvStatus;
        Button btnApprove;
        Button btnDecline;
        android.widget.ImageButton btnDelete;
        LinearLayout layoutActions;

        ViewHolder(View itemView) {
            super(itemView);
            ivDoctorProfile = itemView.findViewById(R.id.ivDoctorProfile);
            tvDoctorName = itemView.findViewById(R.id.tvDoctorName);
            tvDoctorSpecialization = itemView.findViewById(R.id.tvDoctorSpecialization);
            tvDoctorAddress = itemView.findViewById(R.id.tvDoctorAddress);
            tvDoctorEmail = itemView.findViewById(R.id.tvDoctorEmail);
            tvDoctorPhone = itemView.findViewById(R.id.tvDoctorPhone);
            tvLeaveDates = itemView.findViewById(R.id.tvLeaveDates);
            tvLeaveMessage = itemView.findViewById(R.id.tvLeaveMessage);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            btnApprove = itemView.findViewById(R.id.btnApprove);
            btnDecline = itemView.findViewById(R.id.btnDecline);
            btnDelete = itemView.findViewById(R.id.btnDelete);
            layoutActions = itemView.findViewById(R.id.layoutActions);
        }
    }
}
