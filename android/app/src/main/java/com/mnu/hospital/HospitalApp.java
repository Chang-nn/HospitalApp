// 담당: 고영창 (공통) | 앱 시작 시 공통 모듈 준비
package com.mnu.hospital;

import android.app.Application;

import com.mnu.hospital.api.TokenStore;

public class HospitalApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        TokenStore.init(this);
    }
}
