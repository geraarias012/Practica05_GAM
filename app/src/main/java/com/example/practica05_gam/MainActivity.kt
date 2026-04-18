package com.example.practica05_gam

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.database.ktx.database
import com.google.firebase.ktx.Firebase
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.location.LocationComponent
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.engine.LocationEngineRequest
import org.maplibre.android.location.modes.CameraMode


class MainActivity : AppCompatActivity() {
    private val LOCATION_PERMISSION_REQUEST_CODE = 1001
    private lateinit var mapView: MapView
    private lateinit var mapLibreMap: MapLibreMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private val database = Firebase.database
    private val userLocationsRef = database.getReference("user_locations")
    private var newUserLocation: LatLng? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        MapLibre.getInstance(this)

        setContentView(R.layout.activity_main)

        //Poner como si fuera google maps
        mapView = findViewById(R.id.mapView)
        mapView.onCreate(savedInstanceState)
        mapView.getMapAsync { map ->
            val styleUrl = "https://api.maptiler.com/maps/streets/style.json?key=YhH78yA6tVem5hDLOqy5"

            map.setStyle(styleUrl) { style ->
                mapLibreMap = map

                //Habilitar la ubicación del usuario
                enableLocationComponent(style)

                //Obtener la ubicación actual del usuario
                getCurrentLocation { currentLocation ->
                    if (currentLocation != null) {
                        //Poner la camara en la ubicacion actual
                        map.cameraPosition = CameraPosition.Builder()
                            .target(currentLocation) //Usar la ubicación actual
                            .zoom(15.0)//Zoom
                            .build()

                        //Agregar un marcador a mi posicion actual
                        addMarkerToMap("Yo", currentLocation)//Se va a llamar "Yo"

                        //Para los usuarios simulados
                        registerSimulatedLocation()

                        //Observar las ubicaciones en tiempo real y agregarlas al mapa
                        observeUserLocations()
                    }
                }
            }
        }
    }

    //Método para obtener la ubicación actual
    private fun getCurrentLocation(callback: (LatLng?) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    val latLng = LatLng(location.latitude, location.longitude)
                    callback(latLng)
                } else {
                    callback(null)
                }
            }
        } else {
            callback(null)
        }
    }

    private var thirdUserLocation: LatLng? = null //Variable para el tercer usuario


    private fun registerSimulatedLocation() {
        // Simular 2 ubicaciones
        val user2Location = mapOf(
            "latitude" to 22.784068837531024,
            "longitude" to -102.61747470533673
        )
        val user3Location = mapOf(
            "latitude" to 22.77849242601994,
            "longitude" to -102.57343416651466
        )

        userLocationsRef.child("user2").setValue(user2Location)
        userLocationsRef.child("user3").setValue(user3Location)
    }

    private fun observeUserLocations() {
        userLocationsRef.addChildEventListener(object : com.google.firebase.database.ChildEventListener {
            override fun onChildAdded(snapshot: com.google.firebase.database.DataSnapshot, previousChildName: String?) {
                val userId = snapshot.key
                val location = snapshot.getValue(LocationData::class.java)
                if (location != null) {
                    addMarkerToMap(userId, LatLng(location.latitude, location.longitude))
                    if (userId == "prueba") {
                        newUserLocation = LatLng(location.latitude, location.longitude)
                    }
                }
            }

            override fun onChildChanged(snapshot: com.google.firebase.database.DataSnapshot, previousChildName: String?) {
                val userId = snapshot.key
                val location = snapshot.getValue(LocationData::class.java)
                if (location != null) {
                    addMarkerToMap(userId, LatLng(location.latitude, location.longitude))
                    if (userId == "prueba") { //Cambia "prueba" al ID que estás usando para el nuevo usuario
                        newUserLocation = LatLng(location.latitude, location.longitude)
                    }
                }
            }

            override fun onChildRemoved(snapshot: com.google.firebase.database.DataSnapshot) {
            }

            override fun onChildMoved(snapshot: com.google.firebase.database.DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
        })
    }

    private var myLocation: LatLng? = null
    private var otherUserLocation: LatLng? = null
    private var isMyLocationMarkerAdded = false

    private val markersMap = HashMap<String, org.maplibre.android.annotations.Marker>()

    private fun addMarkerToMap(userId: String?, latLng: LatLng) {
        if (userId == "Yo") {
            if (!isMyLocationMarkerAdded) {
                val markerOptions = org.maplibre.android.annotations.MarkerOptions()
                    .position(latLng)
                    .title(userId)
                val marker = mapLibreMap.addMarker(markerOptions)
                markersMap[userId!!] = marker
                isMyLocationMarkerAdded = true
            }
            myLocation = latLng //Actualizar la ubicación actual

            // Guardar la ubicación en la base de datos
            saveMyLocationToDatabase(latLng)
        } else {
            // Agregar marcadores para otros usuarios
            val markerOptions = org.maplibre.android.annotations.MarkerOptions()
                .position(latLng)
                .title(userId)
            val marker = mapLibreMap.addMarker(markerOptions)
            if (userId != null) {
                markersMap[userId] = marker
            }

            when (userId) {
                "user2" -> otherUserLocation = latLng
                        "user3" -> thirdUserLocation = latLng
                    "prueba" -> newUserLocation = latLng // Agregar el otro usuario
            }
        }

        //Dibuja lar las lineas
        if (myLocation != null) {
            if (otherUserLocation != null) {
                drawLineBetweenLocations(myLocation!!, otherUserLocation!!, Color.BLUE) //Línea azul para user2
            }
            if (thirdUserLocation != null) {
                drawLineBetweenLocations(myLocation!!, thirdUserLocation!!, Color.RED) //Línea roja para user3
            }
            if (newUserLocation != null) {
                drawLineBetweenLocations(myLocation!!, newUserLocation!!, Color.GREEN) //Línea verde para el nuevo usuario
            }
        }
    }

    //Método para eliminar un marcador del mapa
    private fun removeMarkerFromMap(userId: String) {
        markersMap[userId]?.let { marker ->
            mapLibreMap.removeMarker(marker) // Eliminar el marcador del mapa
            markersMap.remove(userId) // Eliminar la referencia del mapa
        }
    }


    //Método para guardar la ubicación actual en la base de datos
    private fun saveMyLocationToDatabase(latLng: LatLng) {
        val myLocationData = mapOf(
            "latitude" to latLng.latitude,
            "longitude" to latLng.longitude
        )
        userLocationsRef.child("Yo").setValue(myLocationData)
    }


    private fun drawLineBetweenLocations(from: LatLng, to: LatLng, color: Int) {
        val lineOptions = org.maplibre.android.annotations.PolylineOptions()
            .add(from, to)
            .color(color) //Color de la línea
            .width(5f) //Ancho de la línea
        mapLibreMap.addPolyline(lineOptions)
    }





    /**
     * Enable and configure the LocationComponent for a pulsing circle effect.
     */
    @SuppressLint("MissingPermission")
    private fun enableLocationComponent(style: org.maplibre.android.maps.Style) {
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val locationComponentOptions = LocationComponentOptions.builder(this)
                .pulseEnabled(true) //Hacer el efecto de pulso
                .pulseColor(Color.BLUE) //Que el pulso sea de color azul
                .foregroundTintColor(Color.RED) //Que el centro sea rojo
                .build()

            val locationComponentActivationOptions = LocationComponentActivationOptions.builder(this, style)
                .locationComponentOptions(locationComponentOptions)
                .useDefaultLocationEngine(true)
                .locationEngineRequest(
                    LocationEngineRequest.Builder(1000) //Actualizar cada segundo
                        .setPriority(LocationEngineRequest.PRIORITY_HIGH_ACCURACY)
                        .build()
                )
                .build()

            val locationComponent = mapLibreMap.locationComponent
            locationComponent.activateLocationComponent(locationComponentActivationOptions)
            locationComponent.isLocationComponentEnabled = true
            locationComponent.cameraMode = CameraMode.TRACKING
        } else {
            // Request location permissions
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                mapView.getMapAsync { map ->
                    map.setStyle("https://demotiles.maplibre.org/style.json") { style ->
                        enableLocationComponent(style)
                    }
                }
            } else {
                showToast("Location permission is required to show your location.")
            }
        }
    }



    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onStart() {
        super.onStart()
        mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onStop() {
        super.onStop()
        mapView.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onDestroy() {
        super.onDestroy()
        mapView.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }
}
