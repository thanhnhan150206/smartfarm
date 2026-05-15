package com.example.smartfarmapp2

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Description
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.firebase.database.*

class AnalyticsActivity : AppCompatActivity() {

    private var selectedZone = "A"
    private var listeningZone = "A"
    private var selectedZoneName = "Khu A"

    private lateinit var txtAnalyticsZone: TextView
    private lateinit var txtAnalyticsSummary: TextView
    private lateinit var layoutAnalyticsZones: LinearLayout
    private lateinit var chartTemperature: LineChart
    private lateinit var chartHumidity: LineChart

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var historyListener: ValueEventListener? = null
    private var zonesListListener: ValueEventListener? = null
    private var hasStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analytics)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        txtAnalyticsZone = findViewById(R.id.txtAnalyticsZone)
        txtAnalyticsSummary = findViewById(R.id.txtAnalyticsSummary)
        layoutAnalyticsZones = findViewById(R.id.layoutAnalyticsZones)
        chartTemperature = findViewById(R.id.chartTemperature)
        chartHumidity = findViewById(R.id.chartHumidity)

        setupChart(chartTemperature)
        setupChart(chartHumidity)
        setupNavigation()

        listenZonesList()
        listenSensorHistory()

        hasStarted = true
    }

    override fun onResume() {
        super.onResume()

        if (hasStarted) {
            selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
                .getString("selected_zone", "A") ?: "A"

            listenZonesList()
            listenSensorHistory()
        }
    }

    override fun onPause() {
        super.onPause()
        removeHistoryListener()
    }

    override fun onDestroy() {
        super.onDestroy()
        removeHistoryListener()
        removeZonesListListener()
    }

    private fun saveSelectedZone() {
        getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .edit()
            .putString("selected_zone", selectedZone)
            .apply()

        database.getReference("smart_farm")
            .child("selected_zone")
            .setValue(selectedZone)
    }

    private fun listenZonesList() {
        removeZonesListListener()

        val zonesRef = database.getReference("smart_farm")
            .child("zones")

        zonesListListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                layoutAnalyticsZones.removeAllViews()

                val zones = mutableListOf<Pair<String, String>>()

                for (zoneSnap in snapshot.children) {
                    val id = zoneSnap.key ?: continue

                    val name = zoneSnap.child("name")
                        .getValue(String::class.java) ?: "Khu $id"

                    zones.add(id to name)
                }

                zones.sortBy { it.first }

                for ((id, name) in zones) {
                    addZoneButton(id, name)
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        zonesRef.addValueEventListener(zonesListListener!!)
    }

    private fun removeZonesListListener() {
        zonesListListener?.let {
            database.getReference("smart_farm")
                .child("zones")
                .removeEventListener(it)
        }

        zonesListListener = null
    }

    private fun addZoneButton(zoneId: String, zoneName: String) {
        val button = MaterialButton(this)

        button.text = zoneName
        button.isAllCaps = false
        button.cornerRadius = dpToPx(18)
        button.minWidth = dpToPx(95)
        button.minimumWidth = dpToPx(95)
        button.setPadding(dpToPx(18), 0, dpToPx(18), 0)

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, 0, dpToPx(10), 0)
        button.layoutParams = params

        if (zoneId == selectedZone) {
            button.setBackgroundColor(Color.parseColor("#1B5E20"))
            button.setTextColor(Color.WHITE)
        } else {
            button.setBackgroundColor(Color.parseColor("#C8E6C9"))
            button.setTextColor(Color.parseColor("#1B5E20"))
        }

        button.setOnClickListener {
            selectedZone = zoneId
            selectedZoneName = zoneName
            saveSelectedZone()
            listenZonesList()
            listenSensorHistory()
        }

        layoutAnalyticsZones.addView(button)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun listenSensorHistory() {
        removeHistoryListener()
        listeningZone = selectedZone

        val zoneRef = database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)

        zoneRef.child("name").get().addOnSuccessListener {
            selectedZoneName = it.getValue(String::class.java) ?: "Khu $selectedZone"
            txtAnalyticsZone.text = "Đang xem: $selectedZoneName"
        }

        val historyRef = zoneRef.child("sensor_history")

        historyListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val tempEntries = mutableListOf<Entry>()
                val humidityEntries = mutableListOf<Entry>()

                var index = 0f
                var latestTemp = 0
                var latestHumidity = 0
                var totalTemp = 0
                var totalHumidity = 0
                var maxTemp = Int.MIN_VALUE
                var minTemp = Int.MAX_VALUE
                var maxHumidity = Int.MIN_VALUE
                var minHumidity = Int.MAX_VALUE
                var count = 0

                for (child in snapshot.children) {
                    val temp = child.child("temperature").getValue(Int::class.java) ?: 0
                    val humidity = child.child("humidity").getValue(Int::class.java) ?: 0

                    tempEntries.add(Entry(index, temp.toFloat()))
                    humidityEntries.add(Entry(index, humidity.toFloat()))

                    latestTemp = temp
                    latestHumidity = humidity

                    totalTemp += temp
                    totalHumidity += humidity

                    if (temp > maxTemp) maxTemp = temp
                    if (temp < minTemp) minTemp = temp
                    if (humidity > maxHumidity) maxHumidity = humidity
                    if (humidity < minHumidity) minHumidity = humidity

                    count++
                    index += 1f
                }

                if (count == 0) {
                    txtAnalyticsSummary.text =
                        "Chưa có dữ liệu lịch sử cho $selectedZoneName.\n" +
                                "Hãy mở Home hoặc chờ ESP32 gửi dữ liệu để tạo sensor_history."

                    chartTemperature.clear()
                    chartHumidity.clear()
                    return
                }

                val avgTemp = totalTemp / count
                val avgHumidity = totalHumidity / count

                txtAnalyticsSummary.text =
                    "Dữ liệu $selectedZoneName\n" +
                            "Mẫu dữ liệu: $count\n" +
                            "Nhiệt độ mới nhất: ${latestTemp}°C\n" +
                            "Độ ẩm mới nhất: ${latestHumidity}%\n" +
                            "Nhiệt độ trung bình: ${avgTemp}°C\n" +
                            "Độ ẩm trung bình: ${avgHumidity}%\n" +
                            "Nhiệt độ cao nhất/thấp nhất: ${maxTemp}°C / ${minTemp}°C\n" +
                            "Độ ẩm cao nhất/thấp nhất: ${maxHumidity}% / ${minHumidity}%"

                drawChart(
                    chart = chartTemperature,
                    entries = tempEntries,
                    label = "Nhiệt độ °C",
                    color = Color.parseColor("#D32F2F")
                )

                drawChart(
                    chart = chartHumidity,
                    entries = humidityEntries,
                    label = "Độ ẩm %",
                    color = Color.parseColor("#1976D2")
                )
            }

            override fun onCancelled(error: DatabaseError) {
                txtAnalyticsSummary.text = "Lỗi đọc dữ liệu: ${error.message}"
            }
        }

        historyRef.addValueEventListener(historyListener!!)
    }

    private fun removeHistoryListener() {
        historyListener?.let {
            database.getReference("smart_farm")
                .child("zones")
                .child(listeningZone)
                .child("sensor_history")
                .removeEventListener(it)
        }

        historyListener = null
    }

    private fun setupChart(chart: LineChart) {
        chart.setTouchEnabled(true)
        chart.setPinchZoom(true)
        chart.setDrawGridBackground(false)

        val description = Description()
        description.text = ""
        chart.description = description

        chart.axisRight.isEnabled = false
        chart.xAxis.setDrawGridLines(false)
        chart.axisLeft.setDrawGridLines(true)
        chart.legend.isEnabled = true
    }

    private fun drawChart(
        chart: LineChart,
        entries: List<Entry>,
        label: String,
        color: Int
    ) {
        val dataSet = LineDataSet(entries, label)
        dataSet.color = color
        dataSet.setCircleColor(color)
        dataSet.lineWidth = 3f
        dataSet.circleRadius = 4f
        dataSet.valueTextSize = 10f
        dataSet.setDrawFilled(true)
        dataSet.fillAlpha = 40
        dataSet.fillColor = color

        chart.data = LineData(dataSet)
        chart.invalidate()
    }

    private fun setupNavigation() {
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_analytics

        bottomNavigation.setOnItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_devices -> {
                    startActivity(Intent(this, DevicesActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_analytics -> true

                R.id.nav_alerts -> {
                    startActivity(Intent(this, AlertsActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    finish()
                    true
                }

                else -> false
            }
        }
    }
}