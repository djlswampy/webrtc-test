package com.example.videoexam;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.annotation.TargetApi;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;
import org.webrtc.Camera1Enumerator;
import org.webrtc.CameraVideoCapturer;
import org.webrtc.DataChannel;
import org.webrtc.EglBase;
import org.webrtc.IceCandidate;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.RendererCommon;
import org.webrtc.SoftwareVideoDecoderFactory;
import org.webrtc.SoftwareVideoEncoderFactory;
import org.webrtc.SurfaceTextureHelper;
import org.webrtc.SurfaceViewRenderer;
import org.webrtc.VideoCapturer;
import org.webrtc.VideoDecoderFactory;
import org.webrtc.VideoEncoderFactory;
import org.webrtc.VideoSource;
import org.webrtc.VideoTrack;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    VideoCapturer videoCapturer;
    public static final String VIDEO_TRACK_ID = "ARDAMSv0";
    SurfaceTextureHelper surfaceTextureHelper;
    EglBase rootEglBase;
    EglBase.Context eglBaseContext;
    public PeerConnectionFactory peerConnectionFactory;
    SurfaceViewRenderer renderer;
    private static final int PERMISSION_REQUEST = 2;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        //새로운 EglBase 인스턴스를 생성합니다. 이는 OpenGL ES 컨텍스트를 제공합니다.
        rootEglBase = EglBase.create();
        //rootEglBase에서 EGL 컨텍스트를 가져와 eglBaseContext에 할당합니다.
        eglBaseContext= rootEglBase.getEglBaseContext();
        //SurfaceTextureHelper는 Android의 WebRTC 라이브러리에서 비디오 프레임 처리에 사용되는 중요한 클래스입니다.
        // 이 클래스의 주요 역할은 비디오 프레임의 텍스처를 관리하고 OpenGL ES(Embedded Systems) 컨텍스트에서 비디오 프레임을 효율적으로 처리하는 것입니다.
        //Thread.currentThread().getName()는 현재 스레드의 이름을 제공하고, eglBaseContext는 OpenGL ES 컨텍스트를 나타냅니다.
        // 이를 통해 SurfaceTextureHelper는 비디오 프레임 처리를 위한 별도의 스레드와 컨텍스트를 설정합니다.
        surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().getName(), eglBaseContext);

        //PeerConnectionFactory를 초기화합니다. 이 클래스는 WebRTC 연결을 위한 주요 팩토리 역할을 합니다.
        //setEnableInternalTracer(true)는 내부 추적 기능을 활성화하여 디버깅과 성능 모니터링을 용이하게 합니다.
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions
                .builder(getApplicationContext())
                .setEnableInternalTracer(true)
                .createInitializationOptions());

        //PeerConnectionFactory의 옵션을 설정합니다.
        //Options 객체를 생성하기만 하고, 그 속성이나 구체적인 옵션을 설정하지는 않습니다.
        //PeerConnectionFactory.Options 클래스는 WebRTC 연결을 만들고 관리할 때 사용되는 다양한 설정을 제공합니다.
        // 이 옵션들은 네트워크 행위, 보안 설정, 성능 최적화 등과 관련된 것들일 수 있습니다.
        // 예를 들어, 네트워크 연결 방식, STUN/TURN 서버 설정, 데이터 채널 설정, 오디오/비디오 처리와 관련된 설정 등이 포함될 수 있습니다.
        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();
        //현재 설정된 옵션을 로그로 출력합니다.
        Log.i("options : ",options.toString());

        //비디오 인코더 및 디코더 팩토리의 선언입니다. 이들은 비디오 스트림의 인코딩 및 디코딩을 담당합니다.
        VideoEncoderFactory encoderFactory;
        VideoDecoderFactory decoderFactory;
        //소프트웨어 기반 비디오 인코더 팩토리를 생성합니다.
        encoderFactory = new SoftwareVideoEncoderFactory();
        decoderFactory = new SoftwareVideoDecoderFactory();

        //PeerConnectionFactory의 인스턴스를 생성합니다.
        //설정된 옵션, 비디오 인코더 팩토리, 비디오 디코더 팩토리를 이용하여 팩토리를 구성합니다.
        //이 팩토리는 WebRTC 연결에 필요한 비디오 및 오디오 트랙을 생성하는 데 사용됩니다.
        peerConnectionFactory = PeerConnectionFactory.builder()
                .setOptions(options)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory();

        requestPermissions();

        renderer = findViewById(R.id.view);

    }

    //WebRTC를 사용하여 로컬 비디오 트랙을 설정하고 렌더링하는 메소드
    public void getVideoTrack(){
        //renderer.setMirror(false); 이 코드는 안드로이드에서 WebRTC 비디오 스트리밍을 다룰 때 사용되는 SurfaceViewRenderer 객체의 한 기능을 설정하는 부분입니다.
        //renderer 객체의 미러링을 비활성화합니다. 이는 비디오 스트림을 미러링하지 않고 원본 그대로 표시하겠다는 의미입니다.
        //미러링은 화면에 표시되는 이미지나 비디오를 거울처럼 반전시키는 것을 의미합니다. 특히, 전면 카메라(셀피 카메라)로 촬영할 때 많이 사용됩니다.
        // 사용자가 화면을 볼 때 자신의 모습이 실제 거울에 비친 것처럼 보이게 하기 위해 이미지를 수평으로 반전시킵니다.
        renderer.setMirror(false);

        //renderer 객체를 초기화합니다. 여기서 eglBaseContext는 OpenGL ES 컨텍스트를 나타냅니다. 이는 비디오 렌더링에 사용됩니다.
        //RendererCommon.RendererEvents()는 비디오 렌더링 이벤트에 대한 콜백을 정의하는 익명 클래스입니다.
        //onFirstFrameRendered: 첫 프레임이 렌더링될 때 호출됩니다. 여기서는 로그를 출력합니다.
        //onFrameResolutionChanged: 프레임의 해상도나 회전이 변경될 때 호출됩니다. 여기서도 로그를 출력합니다.
        renderer.init(eglBaseContext,  new RendererCommon.RendererEvents() {
            //            첫 번째 프레임이 렌더링되면 콜백이 실행됩니다.
            @Override
            public void onFirstFrameRendered() {
                Log.i("RendererEvents","onFirstFrameRendered");
//                box.setVisiProfile(false);

            }
            //            렌더링된 프레임 해상도 또는 회전이 변경되면 콜백이 실행됩니다.
            @Override
            public void onFrameResolutionChanged(int i, int i1, int i2) {
                Log.i("RendererEvents","onFrameResolutionChanged");


            }

        });


//        //새로운 EglBase 인스턴스를 생성합니다. 이는 OpenGL ES 컨텍스트를 제공합니다.
//        rootEglBase = EglBase.create();
//        //rootEglBase에서 EGL 컨텍스트를 가져와 eglBaseContext에 할당합니다.
//        eglBaseContext= rootEglBase.getEglBaseContext();
//        //SurfaceTextureHelper는 Android의 WebRTC 라이브러리에서 비디오 프레임 처리에 사용되는 중요한 클래스입니다.
//        // 이 클래스의 주요 역할은 비디오 프레임의 텍스처를 관리하고 OpenGL ES(Embedded Systems) 컨텍스트에서 비디오 프레임을 효율적으로 처리하는 것입니다.
//        //Thread.currentThread().getName()는 현재 스레드의 이름을 제공하고, eglBaseContext는 OpenGL ES 컨텍스트를 나타냅니다.
//        // 이를 통해 SurfaceTextureHelper는 비디오 프레임 처리를 위한 별도의 스레드와 컨텍스트를 설정합니다.
//        surfaceTextureHelper = SurfaceTextureHelper.create(Thread.currentThread().getName(), eglBaseContext);
//
//        //PeerConnectionFactory를 초기화합니다. 이 클래스는 WebRTC 연결을 위한 주요 팩토리 역할을 합니다.
//        //setEnableInternalTracer(true)는 내부 추적 기능을 활성화하여 디버깅과 성능 모니터링을 용이하게 합니다.
//        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions
//                .builder(getApplicationContext())
//                .setEnableInternalTracer(true)
//                .createInitializationOptions());
//
//        //PeerConnectionFactory의 옵션을 설정합니다.
//        //Options 객체를 생성하기만 하고, 그 속성이나 구체적인 옵션을 설정하지는 않습니다.
//        //PeerConnectionFactory.Options 클래스는 WebRTC 연결을 만들고 관리할 때 사용되는 다양한 설정을 제공합니다.
//        // 이 옵션들은 네트워크 행위, 보안 설정, 성능 최적화 등과 관련된 것들일 수 있습니다.
//        // 예를 들어, 네트워크 연결 방식, STUN/TURN 서버 설정, 데이터 채널 설정, 오디오/비디오 처리와 관련된 설정 등이 포함될 수 있습니다.
//        PeerConnectionFactory.Options options = new PeerConnectionFactory.Options();
//        //현재 설정된 옵션을 로그로 출력합니다.
//        Log.i("options : ",options.toString());
//
//        //비디오 인코더 및 디코더 팩토리의 선언입니다. 이들은 비디오 스트림의 인코딩 및 디코딩을 담당합니다.
//        VideoEncoderFactory encoderFactory;
//        VideoDecoderFactory decoderFactory;
//        //소프트웨어 기반 비디오 인코더 팩토리를 생성합니다.
//        encoderFactory = new SoftwareVideoEncoderFactory();
//        decoderFactory = new SoftwareVideoDecoderFactory();
//
//        //PeerConnectionFactory의 인스턴스를 생성합니다.
//        //설정된 옵션, 비디오 인코더 팩토리, 비디오 디코더 팩토리를 이용하여 팩토리를 구성합니다.
//        //이 팩토리는 WebRTC 연결에 필요한 비디오 및 오디오 트랙을 생성하는 데 사용됩니다.
//        peerConnectionFactory = PeerConnectionFactory.builder()
//                .setOptions(options)
//                .setVideoEncoderFactory(encoderFactory)
//                .setVideoDecoderFactory(decoderFactory)
//                .createPeerConnectionFactory();


        //getLocalVideo(true) 메소드를 호출하여 로컬 비디오 트랙을 가져옵니다.
        // 그리고 이 비디오 트랙을 renderer에 연결합니다. true는 전면 카메라를 사용하겠다는 의미입니다.
        (getLocalVideo(true)).addSink(renderer);

    }

    //이 메소드는 Android 앱에서 WebRTC를 사용하여 로컬 비디오 트랙을 생성하는 과정을 담고 있습니다.
    // 내 기기의 (카메라 소스로 얻은) video track을 반환한다.
    //getLocalVideo라는 공개 메소드를 정의합니다. 이 메소드는 boolean 타입의 status 매개변수를 받아, 이를 기반으로 앞 또는 뒤 카메라를 선택합니다.
    public VideoTrack getLocalVideo(boolean status){

        VideoTrack localVideo;
        // 앞 카메라 요청
        //createCameraCapturer 메소드를 호출하여 VideoCapturer 객체를 초기화합니다. status 값에 따라 전면 또는 후면 카메라를 선택합니다.
        videoCapturer = createCameraCapturer(status);
        Log.w("createCameraCapturer",videoCapturer.toString());

        //. 이 코드 부분은 WebRTC 기반 애플리케이션에서 비디오 소스를 생성하는 과정을 다룹니다.
        //여기서 createVideoSource 메소드는 VideoSource 객체를 생성합니다.
        // VideoSource 객체는 비디오 데이터의 소스를 나타내며, 이 데이터는 나중에 통신 상대방에게 전송됩니다.
        //videoCapturer.isScreencast()는 VideoCapturer 객체의 메소드로,
        // 현재 캡처 중인 것이 스크린 캐스팅(화면 공유)인지 아니면 카메라 캡처인지를 나타냅니다.
        // 스크린 캐스팅이라면 이 메소드는 true를 반환하고, 그렇지 않으면 false를 반환합니다.
        VideoSource videoSource = peerConnectionFactory.createVideoSource(videoCapturer.isScreencast());

        //videoCapturer를 초기화합니다
        //surfaceTextureHelper: 비디오 프레임을 처리하고 텍스처로 관리하는 데 사용됩니다. 이는 비디오 프레임을 OpenGL ES 컨텍스트에서 렌더링하기 위해 필요합니다.
        //videoSource.getCapturerObserver(): VideoSource의 캡처 관찰자(observer)를 가져옵니다.
        // 이 관찰자는 비디오 캡처 이벤트(예: 캡처 시작, 캡처 중지, 프레임 도착 등)를 수신하고 처리합니다.
        videoCapturer.initialize(surfaceTextureHelper, getApplicationContext(), videoSource.getCapturerObserver());
        /* 비디오 프레임 처리
        비디오 프레임 처리는 이러한 각각의 프레임을 캡처, 변환, 표시 또는 저장하는 작업을 의미합니다.
        예를 들어, 카메라에서 캡처한 원시 비디오 데이터를 압축하거나, 특정 형식으로 변환하는 작업 등이 포함됩니다.*/



        // 비디오 캡쳐 : getUserMedia 로 스트림 받아오기 시작?

        //videoCapturer 객체의 startCapture 메소드를 호출하여 비디오 캡처를 시작합니다.
        //240, 320, 30은 비디오 캡처의 설정을 나타냅니다:
        //첫 번째 숫자 240은 비디오의 너비(픽셀 단위)입니다.
        //두 번째 숫자 320은 비디오의 높이(픽셀 단위)입니다.
        //세 번째 숫자 30은 초당 프레임 수(FPS)를 의미합니다.
        //이 설정은 카메라가 캡처할 비디오의 해상도와 프레임 속도를 지정합니다.
        videoCapturer.startCapture(240, 320, 30);

        //peerConnectionFactory 객체를 사용하여 새로운 VideoTrack를 생성합니다. 이 VideoTrack는 캡처된 비디오 스트림을 나타냅니다.
        //VIDEO_TRACK_ID는 이 비디오 트랙의 고유 식별자(ID)입니다. 이 ID는 트랙을 구별하는 데 사용됩니다.
        //videoSource는 VideoCapturer에서 생성된 비디오 소스를 나타냅니다. 이 소스는 위에서 초기화된 VideoCapturer를 통해 캡처된 비디오 데이터를 제공합니다.
        localVideo = peerConnectionFactory.createVideoTrack(VIDEO_TRACK_ID, videoSource);

        return localVideo;

    }


    //이 코드는 Android 앱에서 카메라를 사용하여 비디오 캡쳐 객체를 생성하는 과정을 담고 있습니다
    //이 메소드는 boolean 타입의 매개변수 isFront를 받아, 전면 카메라를 사용할 것인지, 후면 카메라를 사용할 것인지를 결정합니다.
    private VideoCapturer createCameraCapturer(boolean isFront) {

        /*API 버전: Camera1Enumerator는 구버전 Camera1 API를, Camera2Enumerator는 새로운 Camera2 API를 사용합니다.
        기능성: Camera2 API는 더 많은 기능과 세밀한 제어를 제공하지만, 구현이 복잡합니다.
        호환성: Camera1 API는 오래된 Android 기기와 더 호환되며, Camera2 API는 새로운 기기에서 더 잘 작동합니다.*/

        //Camera1Enumerator 객체를 생성합니다. 이 객체는 사용 가능한 카메라 장치를 열거(목록화)하는 데 사용됩니다. false 매개변수는 기본 카메라 API를 사용하겠다는 의미입니다.
        Camera1Enumerator enumerator = new Camera1Enumerator(false);
        //사용 가능한 카메라 장치의 이름 목록을 가져옵니다.
        final String[] deviceNames = enumerator.getDeviceNames();

        // 사용 가능한 각 카메라 장치에 대해 반복문을 실행합니다.
        for (String deviceName : deviceNames) {

            //isFront가 true이면 전면 카메라, false이면 후면 카메라를 확인합니다.
            if (isFront ? enumerator.isFrontFacing(deviceName) : enumerator.isBackFacing(deviceName)) {

                //해당 카메라 장치를 사용하여 VideoCapturer 객체를 생성합니다.
                //CameraEventsHandler는 카메라 관련 이벤트를 처리하는 핸들러입니다.
                VideoCapturer videoCapturer = enumerator.createCapturer(deviceName, new CameraVideoCapturer.CameraEventsHandler() {
                    @Override
                    public void onCameraError(String s) {
                        Log.w("onCameraError",s);
                    }

                    @Override
                    public void onCameraDisconnected() {
                        Log.w("onCameraDisconnected","");

                    }

                    @Override
                    public void onCameraFreezed(String s) {
                        Log.w("onCameraFreezed",s);

                    }

                    @Override
                    public void onCameraOpening(String s) {
                        Log.w("onCameraOpening",s);

                    }

                    @Override
                    public void onFirstFrameAvailable() {
                        Log.w("onFirstFrameAvailable","");

                    }

                    @Override
                    public void onCameraClosed() {
                        Log.w("onCameraClosed","");
                    }
                });

                //만약 VideoCapturer 객체가 성공적으로 생성되었다면, 이 객체를 반환합니다.
                if (videoCapturer != null) {
                    return videoCapturer;
                }
            }
        }

        //사용 가능한 카메라가 없거나, 적절한 VideoCapturer 객체를 생성하지 못했을 경우, null을 반환합니다.
        return null;

    }


    @TargetApi(Build.VERSION_CODES.M)
    private void requestPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            // Dynamic permissions are not required before Android M.
//            onPermissionsGranted();
            return;
        }

        String[] missingPermissions = getMissingPermissions();
        if (missingPermissions.length != 0) {
            requestPermissions(missingPermissions, PERMISSION_REQUEST);
        } else {
//            onPermissionsGranted();
        }
    }


    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST) {
            String[] missingPermissions = getMissingPermissions();

            getVideoTrack();

        }

    }
    private void onPermissionsGranted() {
        // If an implicit VIEW intent is launching the app, go directly to that URL.
        final Intent intent = getIntent();

    }
    @TargetApi(Build.VERSION_CODES.M)
    private String[] getMissingPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return new String[0];
        }

        PackageInfo info;
        try {
            info = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w("TAG", "Failed to retrieve permissions.");
            return new String[0];
        }

        if (info.requestedPermissions == null) {
            Log.w("TAG", "No requested permissions.");
            return new String[0];
        }

        ArrayList<String> missingPermissions = new ArrayList<>();
        for (int i = 0; i < info.requestedPermissions.length; i++) {
            if ((info.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) == 0) {
                missingPermissions.add(info.requestedPermissions[i]);
            }
        }
        Log.d("TAG", "Missing permissions: " + missingPermissions);

        return missingPermissions.toArray(new String[missingPermissions.size()]);

    }


//    private void checkAndRequestPermissions() {
//        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
//                || ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
//
//            ActivityCompat.requestPermissions(this,
//                    new String[]{android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO},
//                    MY_PERMISSIONS_REQUEST_CAMERA_AND_AUDIO);
//        } else {
//            Log.d("permission", "권한 확인");
//
//            //WebRTCVideoManager 초기화
//            WebRTCVideoManager webRTCVideoManager = new WebRTCVideoManager(binding.myVideo, binding.otherVideo);
//
//            // 유저의 기기로 얻은 비디오 스트림을 화면에 출력
//            webRTCVideoManager.attachLocalStream(localVideoTrack);
//
//            Log.d("localVideoTrack", "localVideoTrack : " + localVideoTrack);
//        }
//    }
//
//    @Override
//    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
//        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
//        if (requestCode == MY_PERMISSIONS_REQUEST_CAMERA_AND_AUDIO) {
//            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED && grantResults[1] == PackageManager.PERMISSION_GRANTED) {
//                // 권한이 허용됐을 때 실행할 코드
//
//                Log.d("permission", "권한 확인");
//
//                //WebRTCVideoManager 초기화
//                WebRTCVideoManager webRTCVideoManager = new WebRTCVideoManager(binding.myVideo, binding.otherVideo);
//
//                // 유저의 기기로 얻은 비디오 스트림을 화면에 출력
//                webRTCVideoManager.attachLocalStream(localVideoTrack);
//
//                Log.d("localVideoTrack", "localVideoTrack : " + localVideoTrack);
//            } else {
//                // 권한이 거부됐을 때 실행할 코드
//                Log.d("permission", "권한 거부");
//
//            }
//        }
//    }


//    private void sendIceCandidateToServer(JSONObject candidate) {
//        // Socket.IO 클라이언트 라이브러리를 사용하여 시그널링 서버로 메시지 전송
//        socket.emit("iceCandidate", candidate);
//    }

}