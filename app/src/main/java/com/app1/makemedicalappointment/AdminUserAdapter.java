package com.app1.makemedicalappointment;

import android.text.SpannableString;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.util.DoctorNameFormatter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * RecyclerView Adapter for displaying users in Admin Dashboard
 */
public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.UserViewHolder> {

    private List<Map<String, Object>> users = new ArrayList<>();
    private List<Map<String, Object>> filteredUsers = new ArrayList<>();
    private OnDeleteClickListener deleteListener;
    private OnEditClickListener editListener;
    private OnUserClickListener userClickListener;

    public interface OnDeleteClickListener {
        void onDeleteClick(String uid, String name, String role);
    }

    public interface OnEditClickListener {
        void onEditClick(Map<String, Object> userData);
    }

    /**
     * Called when the admin taps an entire user row (doctor or pharmacy).
     * We'll use this from AdminDashboardActivity to open that user's dashboard.
     */
    public interface OnUserClickListener {
        void onUserClick(Map<String, Object> userData);
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void setOnEditClickListener(OnEditClickListener listener) {
        this.editListener = listener;
    }

    public void setOnUserClickListener(OnUserClickListener listener) {
        this.userClickListener = listener;
    }

    public void setUsers(List<Map<String, Object>> users) {
        this.users = users != null ? users : new ArrayList<>();
        this.filteredUsers = new ArrayList<>(this.users);
        notifyDataSetChanged();
    }
    
    public void filter(String query) {
        filteredUsers.clear();
        if (query == null || query.isEmpty()) {
            filteredUsers.addAll(users);
        } else {
            String lowerQuery = query.toLowerCase();
            for (Map<String, Object> user : users) {
                String name = (String) user.get("name");
                String email = (String) user.get("email");
                if ((name != null && name.toLowerCase().contains(lowerQuery)) ||
                    (email != null && email.toLowerCase().contains(lowerQuery))) {
                    filteredUsers.add(user);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_user, parent, false);
        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        Map<String, Object> user = filteredUsers.get(position);
        
        String name = (String) user.get("name");
        String email = (String) user.get("email");
        String uid = (String) user.get("uid");
        String role = (String) user.get("role");
        String specialist = (String) user.get("specialist");

        // Format doctor names with verified badge
        if ("DOCTOR".equals(role) && name != null) {
            // The name might already be in format "Name (Specialist)" or "Dr. Name (Specialist)"
            String doctorName = name.trim();
            
            // Ensure doctor name has Dr. prefix if not already present
            if (!doctorName.startsWith("Dr.") && !doctorName.startsWith("Dr ")) {
                // Remove Mr./Mrs. prefix if present
                if (doctorName.startsWith("Mr. ")) {
                    doctorName = doctorName.substring(4);
                } else if (doctorName.startsWith("Mrs. ")) {
                    doctorName = doctorName.substring(5);
                }
                doctorName = "Dr. " + doctorName;
            }
            
            // Always format with verified badge
            SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(holder.itemView.getContext(), doctorName);
            holder.tvUserName.setText(formattedName);
            
            // Show specialist badge if available
            if (specialist != null && !specialist.isEmpty() && holder.tvSpecialist != null) {
                holder.tvSpecialist.setText(specialist);
                holder.tvSpecialist.setVisibility(View.VISIBLE);
            } else if (holder.tvSpecialist != null) {
                holder.tvSpecialist.setVisibility(View.GONE);
            }
            
            // Debug logging
            android.util.Log.d("AdminUserAdapter", "Doctor name formatted - Original: '" + name + "' | Formatted: '" + doctorName + "' | Spannable length: " + formattedName.length());
        } else if ("PHARMACY".equals(role) && name != null) {
            // Format pharmacy names with verified badge
            String pharmacyName = name.trim();
            SpannableString formattedName = DoctorNameFormatter.formatPharmacyNameWithBadge(holder.itemView.getContext(), pharmacyName);
            holder.tvUserName.setText(formattedName);
            
            // Hide specialist badge for pharmacies
            if (holder.tvSpecialist != null) {
                holder.tvSpecialist.setVisibility(View.GONE);
            }
            
            // Debug logging
            android.util.Log.d("AdminUserAdapter", "Pharmacy name formatted - Original: '" + name + "'");
        } else {
            // For other roles, just show the name
            holder.tvUserName.setText(name != null ? name : "Unknown");
            if (holder.tvSpecialist != null) {
                holder.tvSpecialist.setVisibility(View.GONE);
            }
        }
        holder.tvUserEmail.setText(email != null ? email : "");

        holder.btnEdit.setOnClickListener(v -> {
            if (editListener != null && user != null) {
                editListener.onEditClick(user);
            }
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null && uid != null) {
                deleteListener.onDeleteClick(uid, name, role);
            }
        });

        // Whole row click -> admin wants to view this user's dashboard
        holder.itemView.setOnClickListener(v -> {
            if (userClickListener != null && user != null) {
                userClickListener.onUserClick(user);
            }
        });
    }

    @Override
    public int getItemCount() {
        return filteredUsers.size();
    }

    public void removeUser(String uid) {
        // Remove from both lists
        for (int i = 0; i < users.size(); i++) {
            if (uid.equals(users.get(i).get("uid"))) {
                users.remove(i);
                break;
            }
        }
        for (int i = 0; i < filteredUsers.size(); i++) {
            if (uid.equals(filteredUsers.get(i).get("uid"))) {
                filteredUsers.remove(i);
                notifyItemRemoved(i);
                break;
            }
        }
    }

    static class UserViewHolder extends RecyclerView.ViewHolder {
        TextView tvUserName, tvUserEmail, tvSpecialist;
        ImageButton btnEdit, btnDelete;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvUserEmail = itemView.findViewById(R.id.tvUserEmail);
            tvSpecialist = itemView.findViewById(R.id.tvSpecialist);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}

