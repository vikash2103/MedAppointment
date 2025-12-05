package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AdminChatUserAdapter extends RecyclerView.Adapter<AdminChatUserAdapter.ViewHolder> {

    public interface OnUserClickListener {
        void onUserClick(Map<String, Object> user);
    }

    private final List<Map<String, Object>> users = new ArrayList<>();
    private OnUserClickListener listener;

    public void setOnUserClickListener(OnUserClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Map<String, Object>> list) {
        users.clear();
        if (list != null) {
            users.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_chat_user, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> user = users.get(position);
        String name = (String) user.get("name");
        String role = (String) user.get("role");
        String profileImageUrl = (String) user.get("profileImageUrl");

        holder.tvName.setText(name != null ? name : "User");
        holder.tvSubtitle.setText(role != null ? role : "");
        if (holder.ivAvatar != null) {
            if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
                Glide.with(holder.itemView.getContext())
                        .load(profileImageUrl)
                        .placeholder(R.mipmap.ic_launcher_round)
                        .circleCrop()
                        .into(holder.ivAvatar);
            } else {
                holder.ivAvatar.setImageResource(R.mipmap.ic_launcher_round);
            }
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onUserClick(user);
            }
        });
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        TextView tvSubtitle;
        ImageView ivAvatar;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
        }
    }
}


