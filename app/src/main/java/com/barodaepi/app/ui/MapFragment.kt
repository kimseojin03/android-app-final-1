package com.barodaepi.app.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.barodaepi.app.R
import com.barodaepi.app.data.model.FacilityItem
import com.barodaepi.app.data.model.PlaceResult
import com.barodaepi.app.databinding.FragmentMapBinding
import com.barodaepi.app.service.AiChatService
import com.barodaepi.app.service.OfflineKnowledge
import com.barodaepi.app.service.LocationService
import com.barodaepi.app.service.PlaceSearchService
import com.barodaepi.app.service.ShelterDataService
import com.barodaepi.app.service.ShelterService
import com.barodaepi.app.util.Constants
import com.barodaepi.app.util.FacilityCache
import com.barodaepi.app.util.KakaoNaviHelper
import com.barodaepi.app.util.LocationCache
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.LatLng
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.Poi
import com.kakao.vectormap.camera.CameraAnimation
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.Label
import com.kakao.vectormap.label.LabelLayer
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.label.LabelStyles
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 지도 화면 (메인) — 카카오맵 SDK v2.
 */
class MapFragment : Fragment() {

    companion object {
        private const val TAG = "MapFragment"
    }

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private var userLat: Double = 37.1480
    private var userLng: Double = 127.0770
    private var currentFilter: String = "ALL"
    private val facilitiesCache = mutableMapOf<String, List<FacilityItem>>()

    private var kakaoMap: KakaoMap? = null
    private var facilityLayer: LabelLayer? = null

    private var fusedClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private var isTrackingLocation = false
    private var hasShownLocationPicker = false
    private var isManualLocation = false  // 수동 위치 설정 시 GPS 추적 중지
    private var wasOffline = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var styleEmergency: LabelStyles? = null
    private var styleHospital: LabelStyles? = null
    private var stylePolice: LabelStyles? = null
    private var styleShelter: LabelStyles? = null
    private var styleFire: LabelStyles? = null
    private var styleUser: LabelStyles? = null
    private var styleSearch: LabelStyles? = null

    private val facilityTagMap = mutableMapOf<String, FacilityItem>()

    data class CityLocation(val name: String, val lat: Double, val lng: Double)
    private val koreanCities = listOf(
        CityLocation("오산시", 37.1480, 127.0770),
        CityLocation("수원시", 37.2636, 127.0286),
        CityLocation("화성시 동탄", 37.2007, 127.0753),
        CityLocation("평택시", 37.0833, 127.0500),
        CityLocation("용인시", 37.2411, 127.1776),
        CityLocation("성남시 분당", 37.3500, 127.1217),
        CityLocation("고양시 일산", 37.6584, 126.8320),
        CityLocation("서울 강남", 37.4979, 127.0276),
        CityLocation("서울 종로", 37.5700, 126.9920),
        CityLocation("서울 영등포", 37.5264, 126.8964),
        CityLocation("서울 용산", 37.5322, 126.9818),
        CityLocation("서울 마포", 37.5572, 126.9081),
        CityLocation("서울 송파", 37.5145, 127.1057),
        CityLocation("인천 부평", 37.5063, 126.7250),
        CityLocation("인천 연수", 37.4070, 126.6600),
        CityLocation("부산시", 35.1796, 129.0756),
        CityLocation("대구시", 35.8714, 128.6014),
        CityLocation("대전시", 36.3504, 127.3845),
        CityLocation("광주시", 35.1595, 126.8526),
        CityLocation("울산시", 35.5384, 129.3114),
        CityLocation("세종시", 36.4800, 127.2890),
        CityLocation("제주시", 33.4996, 126.5312),
        CityLocation("춘천시", 37.8813, 127.7298),
        CityLocation("강릉시", 37.7519, 128.8761),
        CityLocation("청주시", 36.6256, 127.4602),
        CityLocation("천안시", 36.8151, 127.1139),
        CityLocation("전주시", 35.8468, 127.1297),
        CityLocation("목포시", 34.8071, 126.3920),
        CityLocation("포항시", 36.0190, 129.3435),
        CityLocation("창원시", 35.2280, 128.6811)
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        try {
            fusedClient = LocationServices.getFusedLocationProviderClient(requireContext())

            val cached = LocationCache.load(requireContext())
            val isConfirmed = LocationCache.isUserConfirmed(requireContext())
            if (cached != null && isConfirmed && isInKorea(cached.first, cached.second)) {
                userLat = cached.first
                userLng = cached.second
            }

            setupButtons()
            setupChips()
            setupKakaoMap()
            registerNetworkCallback()
        } catch (e: Exception) {
            Log.e(TAG, "❌ onViewCreated 크래시", e)
        }
    }

    /** 오프라인→온라인 전환 시 자동 새로고침 */
    private fun registerNetworkCallback() {
        val ctx = context ?: return
        val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        wasOffline = !isOnline()

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                if (wasOffline && _binding != null) {
                    wasOffline = false
                    Log.d(TAG, "✅ 네트워크 복구 — 주변시설 자동 새로고침")
                    activity?.runOnUiThread {
                        if (_binding != null) {
                            Toast.makeText(context ?: return@runOnUiThread,
                                "온라인 전환 — 주변 시설 자동 갱신 중...", Toast.LENGTH_SHORT).show()
                            facilitiesCache.clear()
                            reloadFacilitiesForNewLocation()
                        }
                    }
                }
            }
            override fun onLost(network: android.net.Network) {
                wasOffline = true
                Log.d(TAG, "⚠ 네트워크 끊김 — 오프라인 모드")
            }
        }

        val request = android.net.NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try { cm.registerNetworkCallback(request, networkCallback!!) } catch (_: Exception) {}
    }

    private fun unregisterNetworkCallback() {
        val ctx = context ?: return
        val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let {
            try { cm.unregisterNetworkCallback(it) } catch (_: Exception) {}
        }
        networkCallback = null
    }

    fun onLocationPermissionGranted() {
        if (_binding == null) return
        try {
            startLocationTracking()
            loadEverythingAsync()
        } catch (e: Exception) {
            Log.e(TAG, "❌ onLocationPermissionGranted 크래시", e)
        }
    }

    // ===============================================================
    // 카카오맵 초기화
    // ===============================================================
    private fun setupKakaoMap() {
        if (!com.barodaepi.app.DisasterApp.kakaoSdkInitialized) {
            Log.e(TAG, "❌ KakaoMapSdk 초기화 안 됨 — 에뮬레이터(x86)에서는 카카오맵이 지원되지 않습니다. 실제 기기에서 테스트하세요.")
            binding.tvHeaderRisk.text = "⚠ 카카오맵 SDK 로드 실패 — 실제 기기에서 테스트하세요"
            return
        }
        try {
            binding.mapView.start(
                object : MapLifeCycleCallback() {
                    override fun onMapDestroy() {
                        Log.d(TAG, "카카오맵 destroy")
                    }
                    override fun onMapError(error: Exception) {
                        val msg = "카카오맵 에러: ${error.javaClass.simpleName}: ${error.message}"
                        Log.e(TAG, "❌ $msg", error)
                        try {
                            val ctx = context ?: return
                            // 화면에 에러 메시지 표시 (디버깅용)
                            activity?.runOnUiThread {
                                if (_binding != null) {
                                    binding.tvHeaderRisk.text = msg
                                }
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            }
                        } catch (_: Exception) {}
                    }
                },
                object : KakaoMapReadyCallback() {
                    override fun onMapReady(map: KakaoMap) {
                        try {
                            kakaoMap = map
                            Log.d(TAG, "✅ 카카오맵 준비 완료")
                            initLabelStyles()
                            setupMapInteractions()
                            moveCamera(userLat, userLng, 14)
                            loadEverythingAsync()
                        } catch (e: Exception) {
                            Log.e(TAG, "❌ onMapReady 내부 크래시", e)
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ setupKakaoMap 크래시 — SDK 초기화 또는 MapView 문제", e)
            try {
                Toast.makeText(context ?: return,
                    "지도 초기화 실패: ${e.message}", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {}
        }
    }

    private fun initLabelStyles() {
        val lm = kakaoMap?.labelManager ?: return

        styleEmergency = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_emergency)))
        )
        styleHospital = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_hospital)))
        )
        stylePolice = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_police)))
        )
        styleShelter = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_shelter)))
        )
        styleFire = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_fire)))
        )
        styleUser = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_user)))
        )
        styleSearch = lm.addLabelStyles(
            LabelStyles.from(LabelStyle.from(vectorToBitmap(R.drawable.marker_shelter)))
        )

        facilityLayer = lm.layer
    }

    /** XML 벡터 drawable → Bitmap 변환 (카카오맵 SDK 호환) */
    private fun vectorToBitmap(drawableId: Int, sizeDp: Int = 36): Bitmap {
        val density = resources.displayMetrics.density
        val sizePx = (sizeDp * density).toInt()
        val drawable = ContextCompat.getDrawable(requireContext(), drawableId)
            ?: return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else sizePx
        val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else sizePx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bitmap
    }

    private fun setupMapInteractions() {
        val map = kakaoMap ?: return

        // 지도 일반 클릭 → 정보 시트 닫기
        map.setOnMapClickListener(object : KakaoMap.OnMapClickListener {
            override fun onMapClicked(kakaoMap: KakaoMap, position: LatLng, screenPoint: PointF, poi: Poi) {
                binding.infoSheet.visibility = View.GONE
            }
        })

        // 지도 길게 누르기 → 위치 수동 변경
        map.setOnTerrainLongClickListener(object : KakaoMap.OnTerrainLongClickListener {
            override fun onTerrainLongClicked(kakaoMap: KakaoMap, position: LatLng, screenPoint: PointF) {
                val ctx = context ?: return
                AlertDialog.Builder(ctx)
                    .setTitle("이 위치로 변경할까요?")
                    .setMessage("위도: ${"%.5f".format(position.latitude)}\n경도: ${"%.5f".format(position.longitude)}")
                    .setPositiveButton("변경") { _, _ ->
                        isManualLocation = true
                        stopLocationTracking()  // GPS 추적 중지
                        userLat = position.latitude
                        userLng = position.longitude
                        LocationCache.save(ctx, userLat, userLng, userConfirmed = true)
                        moveCamera(userLat, userLng, 15)
                        updateUserMarker()
                        facilitiesCache.clear()
                        reloadFacilitiesForNewLocation()
                        Toast.makeText(ctx, "위치 변경됨 (내 위치 버튼으로 GPS 복귀)", Toast.LENGTH_LONG).show()
                    }
                    .setNegativeButton("취소", null)
                    .show()
            }
        })

        // 라벨(마커) 클릭 → 정보 시트 표시
        map.setOnLabelClickListener(object : KakaoMap.OnLabelClickListener {
            override fun onLabelClicked(kakaoMap: KakaoMap, layer: LabelLayer, label: Label): Boolean {
                val tag = label.tag as? String ?: return false
                val item = facilityTagMap[tag] ?: return false
                showInfoSheet(item)
                return true
            }
        })
    }

    // ===============================================================
    // 버튼 / 칩 설정
    // ===============================================================
    private fun setupButtons() {
        binding.fab119.setOnClickListener { dial("119") }
        binding.fab112.setOnClickListener { dial("112") }
        binding.fab1339.setOnClickListener { dial("1339") }
        binding.fabMyLocation.setOnClickListener { moveToMyLocation() }
        binding.fabSos.setOnClickListener {
            startActivity(Intent(requireContext(), SosActivity::class.java))
        }

        // 줌 컨트롤 — CameraUpdateFactory.zoomIn()/zoomOut() 사용
        binding.btnZoomIn.setOnClickListener {
            kakaoMap?.moveCamera(CameraUpdateFactory.zoomIn())
        }
        binding.btnZoomOut.setOnClickListener {
            kakaoMap?.moveCamera(CameraUpdateFactory.zoomOut())
        }

        binding.btnCloseSheet.setOnClickListener { binding.infoSheet.visibility = View.GONE }
        binding.ivCompass.setOnClickListener {
            moveCamera(userLat, userLng, 14)
            binding.ivCompass.rotation = 0f
        }
        // 나침반 길게 누르기 → 도시 선택 (위치 수동 변경)
        binding.ivCompass.setOnLongClickListener {
            hasShownLocationPicker = false
            showLocationPickerDialog()
            true
        }
        binding.btnSearch.setOnClickListener { performSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { performSearch(); true } else false
        }

        // 응급 행동요령 (오프라인에서도 작동)
        binding.fabEmergencyGuide.setOnClickListener {
            showEmergencyGuideDialog()
        }

        // 새로고침 버튼 — 온라인으로 주변시설 재검색
        binding.fabRefresh.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            if (isOnline()) {
                Toast.makeText(ctx, "주변 시설 재검색 중...", Toast.LENGTH_SHORT).show()
                facilitiesCache.clear()
                reloadFacilitiesForNewLocation()
            } else {
                Toast.makeText(ctx, "인터넷 연결이 없습니다. WiFi 또는 데이터를 켜주세요.", Toast.LENGTH_LONG).show()
            }
        }

        // 오프라인 다운로드 버튼
        binding.fabOfflineMap.setOnClickListener { showOfflineDownloadDialog() }
    }

    private fun setupChips() {
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipEmergency -> Constants.FACILITY_EMERGENCY
                R.id.chipHospital -> Constants.FACILITY_HOSPITAL
                R.id.chipPolice -> Constants.FACILITY_POLICE
                R.id.chipShelter -> Constants.FACILITY_SHELTER
                R.id.chipFire -> Constants.FACILITY_FIRE
                else -> "ALL"
            }
            redrawMarkers()
        }
    }

    // ===============================================================
    // 도시 선택 다이얼로그
    // ===============================================================
    private fun showLocationPickerDialog() {
        if (hasShownLocationPicker) return
        hasShownLocationPicker = true

        val cityNames = koreanCities.map { it.name }.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("현재 위치를 선택하세요")
            .setMessage("GPS 신호를 받을 수 없습니다.\n도시를 선택하면 주변 시설이 표시됩니다.")
            .setItems(cityNames) { _, which ->
                applySelectedCity(koreanCities[which])
            }
            .setNegativeButton("취소") { _, _ ->
                LocationCache.save(requireContext(), userLat, userLng, userConfirmed = true)
                reloadFacilitiesForNewLocation()
            }
            .setCancelable(false)
            .show()
    }

    private fun applySelectedCity(city: CityLocation) {
        isManualLocation = true   // 도시 선택 = 수동 위치
        stopLocationTracking()    // GPS 추적 중지
        userLat = city.lat
        userLng = city.lng
        LocationCache.save(requireContext(), userLat, userLng, userConfirmed = true)
        moveCamera(userLat, userLng, 14)
        updateUserMarker()
        Toast.makeText(requireContext(),
            "${city.name}(으)로 설정 — 주변 시설 검색 중... (내 위치 버튼으로 GPS 복귀)", Toast.LENGTH_LONG).show()
        facilitiesCache.clear()
        redrawMarkers()
        reloadFacilitiesForNewLocation()
    }

    // ===============================================================
    // 카메라 이동
    // ===============================================================
    private fun moveCamera(lat: Double, lng: Double, zoom: Int) {
        kakaoMap?.moveCamera(
            CameraUpdateFactory.newCenterPosition(LatLng.from(lat, lng), zoom),
            CameraAnimation.from(300)
        )
    }

    // ===============================================================
    // GPS 연속 추적
    // ===============================================================
    @SuppressLint("MissingPermission")
    private fun startLocationTracking() {
        if (isTrackingLocation) return
        if (!LocationService.hasLocationPermission(requireContext())) return
        val client = fusedClient ?: return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L)
            .setMinUpdateIntervalMillis(5_000L)
            .setMinUpdateDistanceMeters(10f)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (isManualLocation) return  // 수동 위치 설정 중 → GPS 무시
                val loc = result.lastLocation ?: return
                if (!isInKorea(loc.latitude, loc.longitude)) return
                val moved = ShelterService.distanceMeters(userLat, userLng, loc.latitude, loc.longitude)
                userLat = loc.latitude; userLng = loc.longitude
                LocationCache.save(requireContext(), userLat, userLng, userConfirmed = true)
                updateUserMarker()
                if (moved > 500) {
                    facilitiesCache.clear()
                    reloadFacilitiesForNewLocation()
                }
            }
        }
        try {
            client.requestLocationUpdates(request, locationCallback!!, Looper.getMainLooper())
            isTrackingLocation = true
        } catch (_: Exception) {}
    }

    private fun stopLocationTracking() {
        locationCallback?.let { fusedClient?.removeLocationUpdates(it) }
        locationCallback = null; isTrackingLocation = false
    }

    // ===============================================================
    // 사용자 마커
    // ===============================================================
    private fun updateUserMarker() {
        val layer = facilityLayer ?: return
        try { layer.remove(layer.getLabel("user_location")) } catch (_: Exception) {}
        try {
            layer.addLabel(
                LabelOptions.from("user_location", LatLng.from(userLat, userLng))
                    .setStyles(styleUser)
                    .setTag("user_location")
            )
        } catch (e: Exception) {
            Log.e(TAG, "사용자 마커 업데이트 실패", e)
        }
    }

    private fun dial(n: String) {
        try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n"))) } catch (_: Exception) {}
    }

    private fun isInKorea(lat: Double, lng: Double) = lat in 33.0..43.5 && lng in 124.0..132.0

    private fun isOnline(): Boolean {
        return try {
            val ctx = context ?: return false
            val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (_: Exception) { false }
    }

    /** 헤더에 가장 가까운 대피소/응급실 거리 표시 */
    private fun updateNearestShelterHeader() {
        if (_binding == null) return
        val shelters = facilitiesCache[Constants.FACILITY_SHELTER].orEmpty()
        val emergencies = facilitiesCache[Constants.FACILITY_EMERGENCY].orEmpty()

        val nearestShelter = shelters.minByOrNull {
            ShelterService.distanceMeters(userLat, userLng, it.latitude, it.longitude)
        }
        val nearestER = emergencies.minByOrNull {
            ShelterService.distanceMeters(userLat, userLng, it.latitude, it.longitude)
        }

        val parts = mutableListOf<String>()
        nearestShelter?.let {
            val d = ShelterService.distanceMeters(userLat, userLng, it.latitude, it.longitude).toInt()
            val dist = if (d >= 1000) "${"%.1f".format(d / 1000.0)}km" else "${d}m"
            parts.add("대피소 $dist")
        }
        nearestER?.let {
            val d = ShelterService.distanceMeters(userLat, userLng, it.latitude, it.longitude).toInt()
            val dist = if (d >= 1000) "${"%.1f".format(d / 1000.0)}km" else "${d}m"
            parts.add("응급실 $dist")
        }

        val total = facilitiesCache.values.sumOf { it.size }
        val ctx = context
        val offlineTag = if (!isOnline() && ctx != null) {
            " [오프라인 · ${FacilityCache.freshnessText(ctx)}]"
        } else ""
        binding.tvHeaderRisk.text = if (parts.isNotEmpty()) {
            "가장 가까운: ${parts.joinToString(" | ")} (총 ${total}개)$offlineTag"
        } else {
            "주변 안전시설을 확인하세요$offlineTag"
        }
    }

    // ===============================================================
    // 데이터 로드
    // ===============================================================
    private fun loadEverythingAsync() {
        if (_binding == null) return
        binding.progressBar.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = context ?: return@launch
            var gpsSuccess = false

            // GPS 위치 받기 (최대 15초 대기)
            try {
                Log.d(TAG, "▶ GPS 위치 요청 시작")
                val loc = LocationService.getCurrentLocation(ctx)
                if (loc != null && isInKorea(loc.latitude, loc.longitude)) {
                    userLat = loc.latitude
                    userLng = loc.longitude
                    LocationCache.save(ctx, userLat, userLng, userConfirmed = true)
                    gpsSuccess = true
                    Log.d(TAG, "✅ GPS 위치 성공: $userLat, $userLng")
                } else {
                    Log.w(TAG, "⚠ GPS 결과 없음 또는 한국 밖: $loc")
                }
            } catch (e: Exception) {
                Log.e(TAG, "GPS 예외: ${e.message}")
            }

            if (_binding == null) return@launch

            // GPS 실패 시 → 캐시 사용, 캐시도 없으면 도시 선택
            if (!gpsSuccess) {
                val cached = LocationCache.load(ctx)
                if (cached != null && isInKorea(cached.first, cached.second)) {
                    userLat = cached.first
                    userLng = cached.second
                    Toast.makeText(ctx, "GPS 신호 약함 — 이전 위치 사용 중", Toast.LENGTH_SHORT).show()
                } else {
                    showLocationPickerDialog()
                }
            }

            moveCamera(userLat, userLng, 15)
            updateUserMarker()
            if (!isManualLocation) startLocationTracking()

            // 시설 로드 (카카오 로컬 API)
            Log.d(TAG, "▶ 시설 검색 시작: lat=$userLat, lng=$userLng")
            loadFacilities()

            if (_binding == null) return@launch

            // 가장 가까운 대피소 거리 표시
            updateNearestShelterHeader()

            if (_binding != null) {
                binding.progressBar.visibility = View.GONE
                redrawMarkers()
            }
        }
    }

    private suspend fun loadFacilities() {
        val ctx = context ?: return
        val categories = listOf(
            Constants.FACILITY_EMERGENCY, Constants.FACILITY_HOSPITAL,
            Constants.FACILITY_POLICE, Constants.FACILITY_SHELTER, Constants.FACILITY_FIRE
        )
        if (isOnline()) {
            var totalLoaded = 0
            for (c in categories) {
                try {
                    val items = ShelterService.fetchNearby(
                        context = ctx.applicationContext,
                        category = c, userLat = userLat, userLng = userLng, limit = 30
                    )
                    facilitiesCache[c] = items
                    totalLoaded += items.size
                    Log.d(TAG, "✅ $c: ${items.size}개 로드")
                    // 오프라인용 캐시 저장
                    if (items.isNotEmpty()) FacilityCache.save(ctx, c, items)
                } catch (e: Exception) {
                    Log.e(TAG, "시설 로드 실패 ($c)", e)
                }
            }
            Log.d(TAG, "✅ 총 ${totalLoaded}개 시설 로드 완료")
            if (totalLoaded == 0) {
                activity?.runOnUiThread {
                    Toast.makeText(ctx,
                        "주변 시설을 찾을 수 없습니다. 인터넷 연결을 확인해주세요.", Toast.LENGTH_LONG).show()
                }
            } else {
                activity?.runOnUiThread {
                    Toast.makeText(ctx,
                        "주변 시설 ${totalLoaded}개 발견", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            // 오프라인: 캐시 데이터 + 내장 대피소 사용
            for (c in categories) {
                if (c == Constants.FACILITY_SHELTER) {
                    // 대피소는 앱 내장 데이터(17,210개)에서 직접 로드
                    try {
                        val govShelters = ShelterDataService.fetchNearby(
                            ctx, userLat, userLng, 5000.0, 30
                        )
                        val cached = FacilityCache.load(ctx, c)
                        // 내장 데이터 + 캐시 합치고 중복 제거
                        val combined = (govShelters + cached).distinctBy {
                            "${it.name}_${"%.4f".format(it.latitude)}_${"%.4f".format(it.longitude)}"
                        }
                        facilitiesCache[c] = combined
                        Log.d(TAG, "✅ 오프라인 대피소: 내장 ${govShelters.size}개 + 캐시 ${cached.size}개")
                    } catch (e: Exception) {
                        facilitiesCache[c] = FacilityCache.load(ctx, c)
                        Log.e(TAG, "오프라인 대피소 로드 실패", e)
                    }
                } else {
                    facilitiesCache[c] = FacilityCache.load(ctx, c)
                }
            }
            val totalCached = facilitiesCache.values.sumOf { it.size }
            activity?.runOnUiThread {
                Toast.makeText(ctx,
                    if (totalCached > 0) "오프라인 모드 — 저장된 시설 ${totalCached}개 표시 중 (대피소 내장 데이터 포함)"
                    else "인터넷 연결 후 다시 시도해주세요.",
                    Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun reloadFacilitiesForNewLocation() {
        val ctx = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            loadFacilities()
            val totalCount = facilitiesCache.values.sumOf { it.size }
            if (_binding != null) {
                redrawMarkers()
                updateNearestShelterHeader()
            }
            Toast.makeText(ctx, "주변 시설 ${totalCount}개 발견", Toast.LENGTH_SHORT).show()
        }
    }

    // ===============================================================
    // 내 위치 이동
    // ===============================================================
    private fun moveToMyLocation() {
        isManualLocation = false  // GPS 추적 복귀
        Toast.makeText(requireContext(), "위치 탐색 중...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val loc = LocationService.getCurrentLocation(requireContext())
            when {
                loc == null || !isInKorea(loc.latitude, loc.longitude) -> {
                    hasShownLocationPicker = false
                    showLocationPickerDialog()
                }
                else -> {
                    userLat = loc.latitude; userLng = loc.longitude
                    LocationCache.save(requireContext(), userLat, userLng, userConfirmed = true)
                    moveCamera(userLat, userLng, 15)
                    updateUserMarker()
                    startLocationTracking()  // GPS 연속 추적 재개
                    facilitiesCache.clear()
                    reloadFacilitiesForNewLocation()
                }
            }
        }
    }

    // ===============================================================
    // 검색
    // ===============================================================
    private fun performSearch() {
        val query = binding.etSearch.text?.toString()?.trim().orEmpty()
        if (query.isBlank()) return
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            val results = PlaceSearchService.search(query, userLat, userLng)
            binding.progressBar.visibility = View.GONE
            if (results.isEmpty()) {
                Toast.makeText(requireContext(),
                    "\"$query\" 검색 결과가 없습니다.", Toast.LENGTH_LONG).show()
                return@launch
            }
            if (results.size > 1) {
                val names = results.map { it.name }.toTypedArray()
                AlertDialog.Builder(requireContext())
                    .setTitle("검색 결과 (${results.size}건)")
                    .setItems(names) { _, which -> showSearchResult(results[which]) }
                    .setNegativeButton("취소", null)
                    .show()
            } else {
                showSearchResult(results.first())
            }
        }
    }

    private fun showSearchResult(place: PlaceResult) {
        moveCamera(place.latitude, place.longitude, 17)
        val layer = facilityLayer ?: return
        try { layer.remove(layer.getLabel("search_result")) } catch (_: Exception) {}
        try {
            val tag = "search_${place.latitude}_${place.longitude}"
            layer.addLabel(
                LabelOptions.from("search_result", LatLng.from(place.latitude, place.longitude))
                    .setStyles(styleSearch)
                    .setTag(tag)
            )
            val item = FacilityItem(tag, place.name, place.fullAddress,
                place.latitude, place.longitude, category = "SEARCH")
            facilityTagMap[tag] = item
            showInfoSheet(item)
        } catch (e: Exception) {
            Log.e(TAG, "검색 마커 추가 실패", e)
        }
    }

    // ===============================================================
    // 마커(라벨) / 정보 시트
    // ===============================================================
    private fun redrawMarkers() {
        val layer = facilityLayer ?: return
        facilityTagMap.clear()
        try { layer.removeAll() } catch (_: Exception) {}

        val toShow = if (currentFilter == "ALL") facilitiesCache.values.flatten()
        else facilitiesCache[currentFilter].orEmpty()

        for (item in toShow) addFacilityLabel(item)
        updateUserMarker()
    }

    private fun addFacilityLabel(item: FacilityItem) {
        val layer = facilityLayer ?: return
        val style = markerStyleFor(item.category) ?: styleShelter ?: return
        val tag = "facility_${item.id}"
        try {
            layer.addLabel(
                LabelOptions.from(tag, LatLng.from(item.latitude, item.longitude))
                    .setStyles(style).setTag(tag)
            )
            facilityTagMap[tag] = item
        } catch (_: Exception) { }
    }

    private fun markerStyleFor(cat: String): LabelStyles? = when (cat) {
        Constants.FACILITY_EMERGENCY -> styleEmergency
        Constants.FACILITY_HOSPITAL -> styleHospital
        Constants.FACILITY_POLICE -> stylePolice
        Constants.FACILITY_SHELTER -> styleShelter
        Constants.FACILITY_FIRE -> styleFire
        else -> styleShelter
    }

    private fun colorBarFor(cat: String) = when (cat) {
        Constants.FACILITY_EMERGENCY -> Color.parseColor("#D4605A")  // 차분한 빨강 (응급실)
        Constants.FACILITY_HOSPITAL -> Color.parseColor("#C4973B")   // 차분한 주황 (일반 병원)
        Constants.FACILITY_POLICE -> Color.parseColor("#5B8DB8")     // 차분한 파랑 (경찰서)
        Constants.FACILITY_SHELTER -> Color.parseColor("#5A9E82")    // 차분한 초록 (대피소)
        Constants.FACILITY_FIRE -> Color.parseColor("#C4973B")       // 차분한 노랑 (소방서)
        else -> Color.parseColor("#8878B5")
    }

    private fun showInfoSheet(item: FacilityItem) {
        val distM = ShelterService.distanceMeters(userLat, userLng, item.latitude, item.longitude).toInt()
        binding.infoColorBar.setBackgroundColor(colorBarFor(item.category))
        binding.tvInfoName.text = item.name
        binding.tvInfoAddress.text = item.address.ifBlank { "주소 정보 없음" }
        binding.tvInfoDistance.text = if (distM >= 1000) "%.1fkm".format(distM / 1000.0) else "${distM}m"
        binding.infoSheet.visibility = View.VISIBLE
        binding.btnNavi.setOnClickListener {
            KakaoNaviHelper.startNavi(requireContext(), item.name, item.latitude, item.longitude)
        }
    }

    // ===============================================================
    // ★ 오프라인 데이터 다운로드
    // ===============================================================
    private var isPreCaching = false

    /** 응급 행동요령 (인터넷 없이 작동) */
    private fun showEmergencyGuideDialog() {
        val ctx = context ?: return
        val guides = arrayOf(
            "지진 발생 시",
            "화재 발생 시",
            "태풍/호우 시",
            "홍수/침수 시",
            "지진해일(쓰나미) 시",
            "폭설/한파 시",
            "정전 시",
            "가스 누출 시"
        )
        AlertDialog.Builder(ctx)
            .setTitle("응급 행동요령 (오프라인 가능)")
            .setItems(guides) { _, which ->
                val answer = OfflineKnowledge.findAnswer(guides[which]) ?: getBuiltInGuide(which)
                AlertDialog.Builder(ctx)
                    .setTitle(guides[which])
                    .setMessage(answer)
                    .setPositiveButton("확인", null)
                    .show()
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    private fun getBuiltInGuide(index: Int): String = when (index) {
        0 -> "1. 탁자 아래로 들어가 몸을 보호하세요\n2. 흔들림이 멈추면 가스·전기를 차단하세요\n3. 건물 밖 넓은 곳으로 대피하세요\n4. 엘리베이터 사용 금지\n5. 여진에 대비하세요"
        1 -> "1. '불이야!' 외치고 119에 신고하세요\n2. 젖은 수건으로 코와 입을 막으세요\n3. 낮은 자세로 대피하세요\n4. 엘리베이터 사용 금지, 계단 이용\n5. 대피 후 인원을 확인하세요"
        2 -> "1. TV·라디오로 태풍 정보를 확인하세요\n2. 창문에 테이프를 붙이세요\n3. 외출을 자제하세요\n4. 지하나 1층은 침수에 대비하세요\n5. 비상용품을 미리 준비하세요"
        3 -> "1. 높은 곳으로 즉시 대피하세요\n2. 지하, 반지하는 즉시 탈출하세요\n3. 하천, 저지대 접근 금지\n4. 차량 이동 자제하세요\n5. 119나 112에 구조 요청하세요"
        4 -> "1. 해안에서 즉시 벗어나세요\n2. 높은 곳(30m 이상)으로 대피하세요\n3. 해일 경보 해제 전까지 해안 접근 금지\n4. 선박은 항구 밖 깊은 바다로\n5. 라디오로 정보를 확인하세요"
        5 -> "1. 수도관 동파 방지 (헌 옷 감기)\n2. 외출 시 체온 유지 (장갑, 목도리)\n3. 노약자·어린이 외출 자제\n4. 차량 연료를 미리 채우세요\n5. 비상식량과 난방용품을 준비하세요"
        6 -> "1. 양초, 손전등을 준비하세요\n2. 냉장고 문을 열지 마세요\n3. 엘리베이터에 갇히면 비상벨을 누르세요\n4. 전기 복구 시 차단기를 확인하세요\n5. 한전 123에 신고하세요"
        7 -> "1. 가스 밸브를 즉시 잠그세요\n2. 환기(창문, 문 열기)하세요\n3. 전기 스위치 조작 금지 (불꽃 위험)\n4. 119에 신고하세요\n5. 건물 밖으로 대피하세요"
        else -> "상세 정보 없음"
    }

    private fun showOfflineDownloadDialog() {
        if (isPreCaching) {
            Toast.makeText(requireContext(), "다운로드 진행 중...", Toast.LENGTH_SHORT).show()
            return
        }
        val items = arrayOf(
            "지도 타일 프리캐시 (반경 3km)",
            "응급실 / 병원", "경찰서 / 지구대", "소방서 / 119안전센터", "대피소"
        )
        val checked = booleanArrayOf(true, true, true, true, true)

        AlertDialog.Builder(requireContext())
            .setTitle("오프라인 데이터 다운로드")
            .setMessage("현재 위치 주변 데이터를 저장합니다.")
            .setMultiChoiceItems(items, checked) { _, w, c -> checked[w] = c }
            .setPositiveButton("다운로드") { _, _ ->
                executeOfflineDownload(checked[0], checked[1], checked[2], checked[3], checked[4])
            }
            .setNegativeButton("취소", null)
            .setNeutralButton("캐시 삭제") { _, _ ->
                FacilityCache.clearAll(requireContext())
                Toast.makeText(requireContext(), "오프라인 시설 데이터 삭제 완료", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun executeOfflineDownload(
        tiles: Boolean, emergency: Boolean, police: Boolean, fire: Boolean, shelter: Boolean
    ) {
        val ctx = context ?: return
        val cats = mutableListOf<String>()
        if (emergency) { cats.add(Constants.FACILITY_EMERGENCY); cats.add(Constants.FACILITY_HOSPITAL) }
        if (police) cats.add(Constants.FACILITY_POLICE)
        if (fire) cats.add(Constants.FACILITY_FIRE)
        if (shelter) cats.add(Constants.FACILITY_SHELTER)

        if (cats.isNotEmpty()) {
            viewLifecycleOwner.lifecycleScope.launch {
                var saved = 0
                for (cat in cats) {
                    val items = facilitiesCache[cat]
                    if (!items.isNullOrEmpty()) {
                        FacilityCache.save(ctx, cat, items); saved += items.size
                    } else {
                        val fresh = ShelterService.fetchNearby(
                            ctx.applicationContext, cat, userLat, userLng, 50
                        )
                        if (fresh.isNotEmpty()) {
                            facilitiesCache[cat] = fresh
                            FacilityCache.save(ctx, cat, fresh); saved += fresh.size
                        }
                    }
                }
                if (_binding != null) redrawMarkers()
                val kb = FacilityCache.totalCacheSize(ctx) / 1024
                Toast.makeText(ctx, "시설 ${saved}개 저장 (${kb}KB)", Toast.LENGTH_LONG).show()
            }
        }
        if (tiles) preCacheMapTiles()
    }

    private fun preCacheMapTiles() {
        val map = kakaoMap ?: return
        isPreCaching = true
        Toast.makeText(requireContext(), "지도 프리캐시 시작...", Toast.LENGTH_SHORT).show()
        binding.progressBar.visibility = View.VISIBLE

        val delta = 0.027; val step = 0.009
        val points = mutableListOf<LatLng>()
        var lat = userLat - delta
        while (lat <= userLat + delta) {
            var lng = userLng - delta
            while (lng <= userLng + delta) {
                points.add(LatLng.from(lat, lng)); lng += step
            }
            lat += step
        }

        lifecycleScope.launch {
            var count = 0
            for (zoom in listOf(11, 13, 15, 17)) {
                for (pt in points) {
                    if (_binding == null || !isPreCaching) break
                    try { map.moveCamera(CameraUpdateFactory.newCenterPosition(pt, zoom)) } catch (_: Exception) {}
                    delay(150); count++
                }
            }
            if (_binding != null) {
                map.moveCamera(
                    CameraUpdateFactory.newCenterPosition(LatLng.from(userLat, userLng), 14),
                    CameraAnimation.from(300)
                )
                binding.progressBar.visibility = View.GONE
                isPreCaching = false
                Toast.makeText(requireContext(), "프리캐시 완료! (${count}개 영역)", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ===============================================================
    // 생명주기
    // ===============================================================
    override fun onResume() {
        super.onResume()
        try {
            if (kakaoMap != null) _binding?.mapView?.resume()
            val ctx = context ?: return
            if (!isManualLocation && LocationService.hasLocationPermission(ctx)) startLocationTracking()
        } catch (e: Exception) {
            Log.e(TAG, "❌ onResume 크래시", e)
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            if (kakaoMap != null) _binding?.mapView?.pause()
            stopLocationTracking()
        } catch (e: Exception) {
            Log.e(TAG, "❌ onPause 크래시", e)
        }
    }

    override fun onDestroyView() {
        stopLocationTracking()
        unregisterNetworkCallback()
        kakaoMap = null; facilityLayer = null
        _binding = null
        super.onDestroyView()
    }
}
