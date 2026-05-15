package com.example.smartfarmapp2

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class ZoneAdapter(
    private val zones: List<ZoneModel>,
    private val getSelectedZone: () -> String,
    private val onSelect: (ZoneModel) -> Unit,
    private val onDelete: (ZoneModel) -> Unit
) : RecyclerView.Adapter<ZoneAdapter.ZoneViewHolder>() {

    class ZoneViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtZoneName: TextView = view.findViewById(R.id.txtZoneName)
        val txtZoneInfo: TextView = view.findViewById(R.id.txtZoneInfo)
        val txtZoneSelected: TextView = view.findViewById(R.id.txtZoneSelected)
        val btnSelectZone: MaterialButton = view.findViewById(R.id.btnSelectZone)
        val btnDeleteZone: MaterialButton = view.findViewById(R.id.btnDeleteZone)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ZoneViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_zone, parent, false)

        return ZoneViewHolder(view)
    }

    override fun onBindViewHolder(holder: ZoneViewHolder, position: Int) {
        val zone = zones[position]
        val selectedZone = getSelectedZone()

        holder.txtZoneName.text = "${zone.name} (${zone.id})"
        holder.txtZoneInfo.text =
            "Nhiệt độ: ${zone.temperature}°C | Độ ẩm: ${zone.humidity}%"

        if (zone.id == selectedZone) {
            holder.txtZoneSelected.visibility = View.VISIBLE
            holder.btnSelectZone.text = "Đang chọn"
            holder.btnSelectZone.isEnabled = false
            holder.btnSelectZone.alpha = 0.55f
        } else {
            holder.txtZoneSelected.visibility = View.GONE
            holder.btnSelectZone.text = "Chọn khu"
            holder.btnSelectZone.isEnabled = true
            holder.btnSelectZone.alpha = 1f
        }

        holder.btnSelectZone.setOnClickListener {
            onSelect(zone)
        }

        if (zone.id == "A" || zone.id == "B") {
            holder.btnDeleteZone.text = "Mặc định"
            holder.btnDeleteZone.isEnabled = false
            holder.btnDeleteZone.alpha = 0.45f
        } else {
            holder.btnDeleteZone.text = "Xóa"
            holder.btnDeleteZone.isEnabled = true
            holder.btnDeleteZone.alpha = 1f
            holder.btnDeleteZone.setOnClickListener {
                onDelete(zone)
            }
        }
    }

    override fun getItemCount(): Int {
        return zones.size
    }
}