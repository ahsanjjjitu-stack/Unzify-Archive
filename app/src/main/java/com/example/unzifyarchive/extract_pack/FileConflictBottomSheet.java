package com.example.unzifyarchive.extract_pack;


import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.internal_storage_pack.FileFormatHelper;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FileConflictBottomSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onDecision(ArchiveExtractor.ConflictDecision decision);
    }

    private static final SimpleDateFormat CONFLICT_DATE_FMT =
            new SimpleDateFormat("MMM d", Locale.getDefault());

    private ArchiveConflict conflict;
    private Listener listener;
    private boolean applyToAll = false;
    private boolean decisionSent = false;

    public static FileConflictBottomSheet newInstance(ArchiveConflict conflict, Listener listener) {
        FileConflictBottomSheet sheet = new FileConflictBottomSheet();
        sheet.conflict = conflict;
        sheet.listener = listener;
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setCancelable(false);
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.bottom_sheet_file_conflict, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvConflictDetails = view.findViewById(R.id.tvConflictDetails);
        TextView tvKeepBothPreview = view.findViewById(R.id.tvKeepBothPreview);
        ImageView ivApplyAllCheck = view.findViewById(R.id.ivApplyAllCheck);

        if (conflict != null && conflict.existingFile != null) {
            File existing = conflict.existingFile;
            String folderName = existing.getParentFile() != null
                    ? existing.getParentFile().getName()
                    : "destination";
            String sizeText = FileFormatHelper.formatBytes(existing.length());
            String dateText = existing.lastModified() > 0
                    ? CONFLICT_DATE_FMT.format(new Date(existing.lastModified()))
                    : "";

            String details = existing.getName() + " is already in " + folderName + ". Existing: " + sizeText;
            if (!dateText.isEmpty()) {
                details += ", modified " + dateText;
            }
            details += ".";
            tvConflictDetails.setText(details);
            tvKeepBothPreview.setText("Save as " + buildKeepBothName(existing.getName()));
        }

        View rowApplyAll = view.findViewById(R.id.rowApplyAll);
        rowApplyAll.setOnClickListener(v -> {
            applyToAll = !applyToAll;
            updateApplyAllUi(ivApplyAllCheck);
        });
        updateApplyAllUi(ivApplyAllCheck);

        view.findViewById(R.id.rowReplace).setOnClickListener(v ->
                sendDecision(new ArchiveExtractor.ConflictDecision(ConflictPolicy.REPLACE, applyToAll, false))
        );
        view.findViewById(R.id.rowSkip).setOnClickListener(v ->
                sendDecision(new ArchiveExtractor.ConflictDecision(ConflictPolicy.SKIP, applyToAll, false))
        );
        view.findViewById(R.id.rowKeepBoth).setOnClickListener(v ->
                sendDecision(new ArchiveExtractor.ConflictDecision(ConflictPolicy.KEEP_BOTH, applyToAll, false))
        );
        view.findViewById(R.id.btnCancelExtraction).setOnClickListener(v ->
                sendDecision(new ArchiveExtractor.ConflictDecision(ConflictPolicy.SKIP, false, true))
        );
    }

    private void updateApplyAllUi(ImageView ivCheck) {
        if (applyToAll) {
            ivCheck.setBackgroundResource(R.drawable.bg_check_circle);
            ivCheck.setColorFilter(Color.WHITE);
        } else {
            ivCheck.setBackgroundResource(R.drawable.bg_un_check_circle);
            ivCheck.clearColorFilter();
        }
    }

    private String buildKeepBothName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            return fileName.substring(0, dot) + " (1)" + fileName.substring(dot);
        }
        return fileName + " (1)";
    }

    private void sendDecision(ArchiveExtractor.ConflictDecision decision) {
        if (decisionSent) return;
        decisionSent = true;
        dismissAllowingStateLoss();
        if (listener != null) {
            listener.onDecision(decision);
        }
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (!decisionSent && listener != null) {
            decisionSent = true;
            listener.onDecision(new ArchiveExtractor.ConflictDecision(ConflictPolicy.SKIP, false, true));
        }
    }
}

