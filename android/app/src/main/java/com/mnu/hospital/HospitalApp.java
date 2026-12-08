// 담당: 고영창 (공통) | 앱 시작 시 공통 모듈 준비
package com.mnu.hospital;

import android.app.Application;

import com.mnu.hospital.api.TokenStore;

/** 앱 전체에서 한 번만 만들어지는 Application. 시작할 때 {@link TokenStore} 를 준비한다. */
public class HospitalApp extends Application {
    /** 저장된 로그인 정보를 읽을 수 있도록 TokenStore 를 초기화한다. */
    @Override
    public void onCreate() {
        super.onCreate();
        TokenStore.init(this);
    }
}
