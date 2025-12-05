package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminMessageAdapter extends RecyclerView.Adapter<AdminMessageAdapter.ViewHolder> {

    public interface OnMessageClickListener {
        void onMessageClick(Map<String, Object> message);
    }

    private List<Map<String, Object>> messages = new ArrayList<>();
    private OnMessageClickListener listener;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());

    public void setOnMessageClickListener(OnMessageClickListener listener) {
        this.listener = listener;
    }

    public void setMessages(List<Map<String, Object>> messages) {
        this.messages = messages != null ? messages : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_message, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> message = messages.get(position);
        
        String messageText = (String) message.get("message");
        Boolean read = (Boolean) message.get("read");
        Object sentAtObj = message.get("sentAt");
        
        holder.tvMessage.setText(messageText != null ? messageText : "");
        
        // Format date
        if (sentAtObj instanceof Number) {
            long sentAt = ((Number) sentAtObj).longValue();
            holder.tvDate.setText(dateFormat.format(new Date(sentAt)));
        } else {
            holder.tvDate.setText("");
        }
        
        // Show unread indicator
        if (read != null && !read) {
            holder.viewUnreadIndicator.setVisibility(View.VISIBLE);
            holder.itemView.setAlpha(1.0f);
        } else {
            holder.viewUnreadIndicator.setVisibility(View.GONE);
            holder.itemView.setAlpha(0.7f);
        }
        
        // Click listener
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onMessageClick(message);
            }
        });
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        TextView tvDate;
        View viewUnreadIndicator;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvDate = itemView.findViewById(R.id.tvDate);
            viewUnreadIndicator = itemView.findViewById(R.id.viewUnreadIndicator);
        }
    }
}

