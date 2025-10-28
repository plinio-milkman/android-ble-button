package com.android.blebutton

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.android.blebutton.BtPermissions.Companion.BLUETOOTH_COARSE_LOCATION_PERMISSION
import com.android.blebutton.BtPermissions.Companion.BLUETOOTH_CONNECT_PERMISSION
import com.android.blebutton.BtPermissions.Companion.BLUETOOTH_FINE_LOCATION_PERMISSION
import com.android.blebutton.BtPermissions.Companion.BLUETOOTH_SCAN_PERMISSION
import java.util.regex.Pattern

class ScanDevicesActivity : AppCompatActivity(), LogCalls {

    private var mListBtDevices: ArrayList<BtDevice> = arrayListOf()
    private var mListBtDevicesView: ListView? = null

    private val bleScanner = object : ScanCallback() {

        override fun onScanFailed(errorCode: Int) {
            printLog(TAG, "onScanFailed(): $errorCode")
        }

        override fun onScanResult(callbackType: Int, result: ScanResult?) {

            checkPermission(
                permission = BLUETOOTH_CONNECT_PERMISSION,
                granted = {
                    result?.device?.let { btResult ->
                        var btDeviceResult = BtDevice(deviceName = btResult.name ?: "-", deviceMacAddress = btResult.address)
                        if (mListBtDevices.takeIf(predicate = { mListBtDevices.contains(btDeviceResult).not() })?.add(btDeviceResult) == true) {
                            var listAdapter = mListBtDevicesView?.adapter as? ListBtDevicesAdapter
                            listAdapter?.notifyDataSetChanged()
                            printLog(TAG, "ADDED: ${btResult.address} - ${btResult.name}")
                        }
                    }
                    printLog(TAG, "onScanResult(): ${result?.device?.address} - ${result?.device?.name}")
                },
                denied = {
                    Toast.makeText(applicationContext, "You must enable Bluetooth permissions", Toast.LENGTH_SHORT).show()
                    return@checkPermission
                })
        }
    }

    private val bluetoothLeScanner: BluetoothLeScanner
        get() {
            val bluetoothManager = applicationContext.getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
            val bluetoothAdapter = bluetoothManager.adapter
            return bluetoothAdapter.bluetoothLeScanner
        }

    private inner class BtDeviceHolder(
        val deviceName: TextView,
        val deviceAddress: TextView
    )

    private inner class ListBtDevicesAdapter(context: Context, resource: Int, listBtDevices: ArrayList<BtDevice>) :
        ArrayAdapter<BtDevice>(context, resource, listBtDevices) {
        private lateinit var btDeviceHolder: BtDeviceHolder

        @SuppressLint("InflateParams")
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            var v = convertView
            if (v == null) {
                val li: LayoutInflater = context.getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater
                v = li.inflate(R.layout.item_listview_scanned_devices, null)
                val deviceNameTextView: TextView = v.findViewById(R.id.deviceNameTextView)
                val deviceAddressTextView: TextView = v.findViewById(R.id.deviceAddressTextView)

                btDeviceHolder =
                    BtDeviceHolder(
                        deviceName = deviceNameTextView,
                        deviceAddress = deviceAddressTextView
                    )

                v.setOnClickListener {
                    when (Pattern.compile("""([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})""").matcher(deviceAddressTextView.text.toString()).matches()) {
                        true -> {
                            val preferences = PreferenceManager.getDefaultSharedPreferences(context)
                            preferences.edit { putString(MyPreference.DEVICE_ADDRESS.name.lowercase(), deviceAddressTextView.text.toString()) }

                            val intent = Intent(context, DeviceActivity::class.java)
                            context.startActivity(intent)


                            printLog(TAG, "Device address saved: ${deviceAddressTextView.text}")
                            Toast.makeText(context, "Device address saved", Toast.LENGTH_SHORT).show()
                        }

                        else -> {
                            printLog(TAG, "Invalid device address: ${deviceAddressTextView.text}")
                            Toast.makeText(context, "Invalid device address", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                v.tag = btDeviceHolder
            } else {
                btDeviceHolder = v.tag as BtDeviceHolder
            }

            getItem(position)?.let { item ->
                btDeviceHolder.deviceName.text = item.deviceName
                btDeviceHolder.deviceAddress.text = item.deviceMacAddress
            }

            return v!!
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        printLog(TAG, "onCreate()")

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan_devices)

        mListBtDevicesView = findViewById(R.id.list_devices)
        mListBtDevicesView?.adapter = ListBtDevicesAdapter(this, R.layout.item_listview_scanned_devices, mListBtDevices)
    }

    override fun onResume() {
        printLog(TAG, "onResume()")
        super.onResume()
    }

    override fun onStart() {
        printLog(TAG, "onStart()")
        super.onStart()

        checkPermission(permission = BLUETOOTH_COARSE_LOCATION_PERMISSION, requestCode = 1, granted = {
            checkPermission(permission = BLUETOOTH_FINE_LOCATION_PERMISSION, requestCode = 2, granted = {
                checkPermission(permission = BLUETOOTH_SCAN_PERMISSION, requestCode = 3, granted = {
                    checkPermission(permission = BLUETOOTH_CONNECT_PERMISSION, requestCode = 4, granted = {
                        bluetoothLeScanner.startScan(bleScanner)
                    })
                })
            })
        })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        when (requestCode) {
            1 -> when (grantResults[0]) {
                PackageManager.PERMISSION_GRANTED -> {
                    printLog(TAG, "onRequestPermissionsResult(PERMISSION_GRANTED) for ACCESS_COARSE_LOCATION")
                    checkPermission(permission = BLUETOOTH_FINE_LOCATION_PERMISSION, requestCode = 2, granted = {
                        checkPermission(permission = BLUETOOTH_SCAN_PERMISSION, requestCode = 3, granted = {
                            checkPermission(permission = BLUETOOTH_CONNECT_PERMISSION, requestCode = 4, granted = {
                                bluetoothLeScanner.startScan(bleScanner)
                            })
                        })
                    })
                }

                else -> {
                    printLog(TAG, "onRequestPermissionsResult(not PERMISSION_GRANTED) for ACCESS_COARSE_LOCATION")
                    Toast.makeText(applicationContext, "You must enable Access coarse location permission", Toast.LENGTH_SHORT).show()
                }
            }

            2 -> when (grantResults[0]) {
                PackageManager.PERMISSION_GRANTED -> {
                    printLog(TAG, "onRequestPermissionsResult(PERMISSION_GRANTED) for ACCESS_FINE_LOCATION")
                    checkPermission(permission = BLUETOOTH_SCAN_PERMISSION, requestCode = 3, granted = {
                        checkPermission(permission = BLUETOOTH_CONNECT_PERMISSION, requestCode = 4, granted = {
                            bluetoothLeScanner.startScan(bleScanner)
                        })
                    })
                }

                else -> {
                    printLog(TAG, "onRequestPermissionsResult(not PERMISSION_GRANTED) for ACCESS_FINE_LOCATION")
                    Toast.makeText(applicationContext, "You must enable Access coarse location permission", Toast.LENGTH_SHORT).show()
                }
            }

            3 -> when (grantResults[0]) {
                PackageManager.PERMISSION_GRANTED -> {
                    checkPermission(permission = BLUETOOTH_CONNECT_PERMISSION, requestCode = 4, granted = {
                        bluetoothLeScanner.startScan(bleScanner)
                    })
                }

                else -> {
                    printLog(TAG, "onRequestPermissionsResult(not PERMISSION_GRANTED) for BLUETOOTH_SCAN")
                    Toast.makeText(applicationContext, "You must enable Bluetooth permission", Toast.LENGTH_SHORT).show()
                }
            }

            4 -> when (grantResults[0]) {
                PackageManager.PERMISSION_GRANTED -> {
                    bluetoothLeScanner.startScan(bleScanner)
                }

                else -> {
                    printLog(TAG, "onRequestPermissionsResult(not PERMISSION_GRANTED) for BLUETOOTH_CONNECT")
                    Toast.makeText(applicationContext, "You must enable Bluetooth Connect permission", Toast.LENGTH_SHORT).show()
                }
            }

            else -> super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        }
    }

    override fun onStop() {
        printLog(TAG, "onStop()")
        super.onStop()
        checkPermission(
            permission = BLUETOOTH_COARSE_LOCATION_PERMISSION,
            granted = { bluetoothLeScanner.stopScan(bleScanner) },
            denied = { return@checkPermission })
    }

    companion object {
        const val TAG = "ScanDevicesActivity"
    }
}
