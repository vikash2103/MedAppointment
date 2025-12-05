package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class PharmacyChatAdapter extends RecyclerView.Adapter<PharmacyChatAdapter.ViewHolder> {

    public static class ChatMessage {
        public String id;
        public String text;
        public String senderRole; // e.g. "PHARMACY", "DOCTOR", "ADMIN"
        public long timestamp;
        public boolean deleted;   // if true, show 'Message deleted'
        public String imageUrl;   // non-null for image messages
        public String documentUrl; // non-null for document messages
        public String documentName; // filename for document messages
        public String audioUrl;   // non-null for audio/voice messages
        public String audioName;  // name for audio messages
    }

    private final List<ChatMessage> messages = new ArrayList<>();
    // Role of "me" in this chat ("PHARMACY" for pharmacy screen, "DOCTOR" for doctor screen, etc.)
    private String myRole = "PHARMACY";

    public interface OnMessageLongClickListener {
        void onMessageLongClick(ChatMessage message);
    }

    private OnMessageLongClickListener longClickListener;

    public interface OnImageClickListener {
        void onImageClick(ChatMessage message);
    }

    private OnImageClickListener imageClickListener;

    public interface OnDocumentClickListener {
        void onDocumentClick(ChatMessage message);
    }

    private OnDocumentClickListener documentClickListener;

    public interface OnAudioClickListener {
        void onAudioClick(ChatMessage message);
    }

    private OnAudioClickListener audioClickListener;

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }

    public void setOnImageClickListener(OnImageClickListener listener) {
        this.imageClickListener = listener;
    }

    public void setOnDocumentClickListener(OnDocumentClickListener listener) {
        this.documentClickListener = listener;
    }

    public void setOnAudioClickListener(OnAudioClickListener listener) {
        this.audioClickListener = listener;
    }

    public void setMyRole(String myRole) {
        this.myRole = myRole;
    }

    public void submitList(List<ChatMessage> list) {
        messages.clear();
        if (list != null) {
            messages.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message_pharmacy_admin, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);
        boolean isMe = myRole != null && msg.senderRole != null
                && myRole.equalsIgnoreCase(msg.senderRole);

        // Reset all views
        holder.layoutMe.setVisibility(View.GONE);
        holder.layoutOther.setVisibility(View.GONE);
        holder.ivImageMe.setVisibility(View.GONE);
        holder.ivImageOther.setVisibility(View.GONE);
        holder.tvMessageMe.setVisibility(View.GONE);
        holder.tvMessageOther.setVisibility(View.GONE);
        holder.layoutAudioMe.setVisibility(View.GONE);
        holder.layoutAudioOther.setVisibility(View.GONE);

        boolean hasImage = msg.imageUrl != null && !msg.imageUrl.isEmpty();
        
        // Detect document messages: format "filename (url)"
        boolean isDocument = false;
        String docName = null;
        String docUrl = null;
        if (msg.text != null && msg.text.contains(" (http") && msg.text.endsWith(")")) {
            int urlStart = msg.text.lastIndexOf(" (http");
            if (urlStart > 0) {
                docName = msg.text.substring(0, urlStart).trim();
                docUrl = msg.text.substring(urlStart + 2, msg.text.length() - 1).trim();
                if (docUrl.startsWith("http")) {
                    isDocument = true;
                    // Store in message object for click listener
                    msg.documentUrl = docUrl;
                    msg.documentName = docName;
                }
            }
        }
        // Also check if documentUrl field is set directly
        if (!isDocument && msg.documentUrl != null && !msg.documentUrl.isEmpty()) {
            isDocument = true;
            docUrl = msg.documentUrl;
            docName = msg.documentName != null ? msg.documentName : "Document";
        }
        
        // Detect audio messages: format "🎤 filename (url)"
        boolean isAudio = false;
        String audioName = null;
        String audioUrl = null;
        if (msg.text != null && msg.text.startsWith("🎤") && msg.text.contains(" (http") && msg.text.endsWith(")")) {
            int urlStart = msg.text.lastIndexOf(" (http");
            if (urlStart > 1) {
                audioName = msg.text.substring(2, urlStart).trim(); // Skip 🎤 emoji
                audioUrl = msg.text.substring(urlStart + 2, msg.text.length() - 1).trim();
                if (audioUrl.startsWith("http")) {
                    isAudio = true;
                    // Store in message object
                    msg.audioUrl = audioUrl;
                    msg.audioName = audioName;
                }
            }
        }
        // Also check if audioUrl field is set directly
        if (!isAudio && msg.audioUrl != null && !msg.audioUrl.isEmpty()) {
            isAudio = true;
            audioUrl = msg.audioUrl;
            audioName = msg.audioName != null ? msg.audioName : "Voice message";
        }

        if (isMe) {
            holder.layoutMe.setVisibility(View.VISIBLE);

            if (msg.deleted) {
                // Hide all other views and show "Message deleted"
                holder.ivImageMe.setVisibility(View.GONE);
                holder.layoutAudioMe.setVisibility(View.GONE);
                holder.tvMessageMe.setVisibility(View.VISIBLE);
                holder.tvMessageMe.setText("Message deleted");
                holder.tvMessageMe.setTextColor(holder.itemView.getResources().getColor(R.color.ml_text_secondary));
                holder.tvMessageMe.setTypeface(null, android.graphics.Typeface.ITALIC);
                holder.tvMessageMe.setPaintFlags(holder.tvMessageMe.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                holder.tvMessageMe.setOnClickListener(null);
            } else if (hasImage) {
                holder.ivImageMe.setVisibility(View.VISIBLE);
                Glide.with(holder.itemView.getContext())
                        .load(msg.imageUrl)
                        .placeholder(R.drawable.bg_chat_bubble_me)
                        .into(holder.ivImageMe);

                holder.ivImageMe.setOnClickListener(v -> {
                    if (imageClickListener != null) {
                        imageClickListener.onImageClick(msg);
                    }
                });
            } else if (isDocument) {
                // Display document as clickable link
                holder.layoutAudioMe.setVisibility(View.GONE);
                holder.tvMessageMe.setVisibility(View.VISIBLE);
                holder.tvMessageMe.setText("📄 " + docName);
                holder.tvMessageMe.setTextColor(holder.itemView.getResources().getColor(android.R.color.white));
                holder.tvMessageMe.setTypeface(null, android.graphics.Typeface.NORMAL);
                holder.tvMessageMe.setPaintFlags(holder.tvMessageMe.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                holder.tvMessageMe.setOnClickListener(v -> {
                    if (documentClickListener != null && msg.documentUrl != null) {
                        documentClickListener.onDocumentClick(msg);
                    }
                });
            } else if (isAudio) {
                // Display audio message with play button and waveform
                holder.layoutAudioMe.setVisibility(View.VISIBLE);
                holder.tvMessageMe.setVisibility(View.GONE);
                
                // Set waveform visualization
                if (holder.tvWaveformMe != null) {
                    holder.tvWaveformMe.setText("●●●●●");
                }
                
                // Set duration (extract from filename or use default)
                String duration = "0:00";
                if (audioName != null && audioName.contains("_")) {
                    // Try to extract duration if stored
                    duration = "0:03"; // Default, can be improved
                }
                if (holder.tvAudioDurationMe != null) {
                    holder.tvAudioDurationMe.setText(duration);
                }
                
                // Play button click
                if (holder.btnPlayAudioMe != null) {
                    holder.btnPlayAudioMe.setOnClickListener(v -> {
                        if (audioClickListener != null && msg.audioUrl != null) {
                            audioClickListener.onAudioClick(msg);
                        }
                    });
                }
            } else {
                holder.tvMessageMe.setVisibility(View.VISIBLE);
                holder.tvMessageMe.setText(msg.text);
                holder.tvMessageMe.setTextColor(holder.itemView.getResources().getColor(android.R.color.white));
                holder.tvMessageMe.setTypeface(null, android.graphics.Typeface.NORMAL);
                holder.tvMessageMe.setOnClickListener(null);
                holder.tvMessageMe.setPaintFlags(holder.tvMessageMe.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            }
        } else {
            holder.layoutOther.setVisibility(View.VISIBLE);

            if (msg.deleted) {
                // Hide all other views and show "Message deleted"
                holder.ivImageOther.setVisibility(View.GONE);
                holder.layoutAudioOther.setVisibility(View.GONE);
                holder.tvMessageOther.setVisibility(View.VISIBLE);
                holder.tvMessageOther.setText("Message deleted");
                holder.tvMessageOther.setTextColor(holder.itemView.getResources().getColor(R.color.ml_text_secondary));
                holder.tvMessageOther.setTypeface(null, android.graphics.Typeface.ITALIC);
                holder.tvMessageOther.setPaintFlags(holder.tvMessageOther.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                holder.tvMessageOther.setOnClickListener(null);
            } else if (hasImage) {
                holder.ivImageOther.setVisibility(View.VISIBLE);
                Glide.with(holder.itemView.getContext())
                        .load(msg.imageUrl)
                        .placeholder(R.drawable.bg_chat_bubble_other)
                        .into(holder.ivImageOther);

                holder.ivImageOther.setOnClickListener(v -> {
                    if (imageClickListener != null) {
                        imageClickListener.onImageClick(msg);
                    }
                });
            } else if (isDocument) {
                // Display document as clickable link
                holder.layoutAudioOther.setVisibility(View.GONE);
                holder.tvMessageOther.setVisibility(View.VISIBLE);
                holder.tvMessageOther.setText("📄 " + docName);
                holder.tvMessageOther.setTextColor(holder.itemView.getResources().getColor(R.color.ml_text_primary));
                holder.tvMessageOther.setTypeface(null, android.graphics.Typeface.NORMAL);
                holder.tvMessageOther.setPaintFlags(holder.tvMessageOther.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                holder.tvMessageOther.setOnClickListener(v -> {
                    if (documentClickListener != null && msg.documentUrl != null) {
                        documentClickListener.onDocumentClick(msg);
                    }
                });
            } else if (isAudio) {
                // Display audio message with play button and waveform
                holder.layoutAudioOther.setVisibility(View.VISIBLE);
                holder.tvMessageOther.setVisibility(View.GONE);
                
                // Set waveform visualization
                if (holder.tvWaveformOther != null) {
                    holder.tvWaveformOther.setText("●●●●●");
                }
                
                // Set duration
                String duration = "0:00";
                if (audioName != null && audioName.contains("_")) {
                    duration = "0:03"; // Default
                }
                if (holder.tvAudioDurationOther != null) {
                    holder.tvAudioDurationOther.setText(duration);
                }
                
                // Play button click
                if (holder.btnPlayAudioOther != null) {
                    holder.btnPlayAudioOther.setOnClickListener(v -> {
                        if (audioClickListener != null && msg.audioUrl != null) {
                            audioClickListener.onAudioClick(msg);
                        }
                    });
                }
            } else {
                holder.tvMessageOther.setVisibility(View.VISIBLE);
                holder.tvMessageOther.setText(msg.text);
                holder.tvMessageOther.setTextColor(holder.itemView.getResources().getColor(R.color.ml_text_primary));
                holder.tvMessageOther.setTypeface(null, android.graphics.Typeface.NORMAL);
                holder.tvMessageOther.setOnClickListener(null);
                holder.tvMessageOther.setPaintFlags(holder.tvMessageOther.getPaintFlags() & ~android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            }
        }

        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onMessageLongClick(msg);
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        LinearLayout layoutMe;
        LinearLayout layoutOther;
        TextView tvMessageMe;
        TextView tvMessageOther;
        ImageView ivImageMe;
        ImageView ivImageOther;
        
        // Audio message views
        LinearLayout layoutAudioMe;
        LinearLayout layoutAudioOther;
        ImageView btnPlayAudioMe;
        ImageView btnPlayAudioOther;
        TextView tvWaveformMe;
        TextView tvWaveformOther;
        TextView tvAudioDurationMe;
        TextView tvAudioDurationOther;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutMe = itemView.findViewById(R.id.layoutMe);
            layoutOther = itemView.findViewById(R.id.layoutOther);
            tvMessageMe = itemView.findViewById(R.id.tvMessageMe);
            tvMessageOther = itemView.findViewById(R.id.tvMessageOther);
            ivImageMe = itemView.findViewById(R.id.ivImageMe);
            ivImageOther = itemView.findViewById(R.id.ivImageOther);
            
            // Audio views
            layoutAudioMe = itemView.findViewById(R.id.layoutAudioMe);
            layoutAudioOther = itemView.findViewById(R.id.layoutAudioOther);
            btnPlayAudioMe = itemView.findViewById(R.id.btnPlayAudioMe);
            btnPlayAudioOther = itemView.findViewById(R.id.btnPlayAudioOther);
            tvWaveformMe = itemView.findViewById(R.id.tvWaveformMe);
            tvWaveformOther = itemView.findViewById(R.id.tvWaveformOther);
            tvAudioDurationMe = itemView.findViewById(R.id.tvAudioDurationMe);
            tvAudioDurationOther = itemView.findViewById(R.id.tvAudioDurationOther);
        }
    }
}


