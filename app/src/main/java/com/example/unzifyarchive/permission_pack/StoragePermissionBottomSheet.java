package com.example.unzifyarchive.permission_pack;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.unzifyarchive.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class StoragePermissionBottomSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onAllowClicked();
        void onNotNowClicked();
    }

    private Listener listener;

    public static StoragePermissionBottomSheet newInstance(Listener listener) {
        StoragePermissionBottomSheet sheet = new StoragePermissionBottomSheet();
        sheet.listener = listener;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.bottom_sheet_allow_access, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView btnNotNow = view.findViewById(R.id.btnNotNow);
        TextView btnAllow = view.findViewById(R.id.btnAllow);

        btnNotNow.setOnClickListener(v -> {
            dismiss();
            if (listener != null) listener.onNotNowClicked();
        });

        btnAllow.setOnClickListener(v -> {
            dismiss();
            if (listener != null) listener.onAllowClicked();
        });
    }
}

