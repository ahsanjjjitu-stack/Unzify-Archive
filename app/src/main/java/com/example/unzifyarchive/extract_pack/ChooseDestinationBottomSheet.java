package com.example.unzifyarchive.extract_pack;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.io.File;
import java.util.List;

public class ChooseDestinationBottomSheet extends BottomSheetDialogFragment {

    public interface Listener {
        void onDestinationChosen(File folder);
    }

    private Listener listener;
    private File currentParent;

    public static ChooseDestinationBottomSheet newInstance(File currentParent, Listener listener) {
        ChooseDestinationBottomSheet sheet = new ChooseDestinationBottomSheet();
        sheet.currentParent = currentParent;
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
        return inflater.inflate(R.layout.bottom_sheet_choose_destination, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        RecyclerView rvDestinations = view.findViewById(R.id.rvDestinations);
        rvDestinations.setLayoutManager(new LinearLayoutManager(requireContext()));

        DestinationFolderAdapter adapter = new DestinationFolderAdapter(folder -> {
            dismiss();
            if (listener != null) listener.onDestinationChosen(folder);
        });
        rvDestinations.setAdapter(adapter);

        List<File> commonFolders = ArchiveStorageHelper.getCommonDestinations();
        adapter.submitFolders(commonFolders);

        view.findViewById(R.id.rowCreateFolder).setOnClickListener(v -> showCreateFolderDialog());
    }

    private void showCreateFolderDialog() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Folder name");

        new AlertDialog.Builder(requireContext())
                .setTitle("Create new folder")
                .setView(input)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = input.getText() != null ? input.getText().toString().trim() : "";
                    File base = currentParent != null
                            ? currentParent
                            : ArchiveStorageHelper.getDefaultDestination(null);
                    File created = ArchiveStorageHelper.createFolderInside(base, name);
                    if (created == null) {
                        Toast.makeText(requireContext(), "Could not create folder", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dismiss();
                    if (listener != null) listener.onDestinationChosen(created);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}

