// 담당: 고영창 (공통) | 응답 공통 처리
// - 성공(2xx): onSuccess(body)
// - 401: 저장된 로그인 정보를 지우고 로그인 화면으로
// - 그 밖의 오류: onError(error) — 기본은 서버 message 를 Toast 로 보여 준다 (필요하면 재정의)
// - 연결 실패: "서버에 연결할 수 없습니다."
// - onComplete(): 결과와 상관없이 응답이 오면 먼저 불린다 (로딩 표시 끄기 등, 필요하면 재정의)
//
// 사용법:
//   api.getDepartments().enqueue(new ApiCallback<List<DepartmentDto>>(this) {
//       @Override public void onSuccess(List<DepartmentDto> body) { ... }
//   });
package com.mnu.hospital.api;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.mnu.hospital.R;
import com.mnu.hospital.api.dto.ErrorResponse;
import com.mnu.hospital.ui.member.MemberView;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public abstract class ApiCallback<T> implements Callback<T> {
    protected final Activity activity;

    protected ApiCallback(Activity activity) {
        this.activity = activity;
    }

    public abstract void onSuccess(T body);

    public void onComplete() {
    }

    public void onError(ErrorResponse.Error error) {
        Toast.makeText(activity, error.message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public final void onResponse(Call<T> call, Response<T> response) {
        if (activity.isFinishing()) {
            return;
        }
        onComplete();
        if (response.isSuccessful()) {
            onSuccess(response.body());
        } else if (response.code() == 401 && TokenStore.isLoggedIn()) {
            TokenStore.clear();
            Toast.makeText(activity, R.string.error_session_expired, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(activity, MemberView.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(intent);
        } else {
            onError(ApiErrorParser.parse(response));
        }
    }

    @Override
    public final void onFailure(Call<T> call, Throwable t) {
        if (activity.isFinishing()) {
            return;
        }
        onComplete();
        Toast.makeText(activity, R.string.error_network, Toast.LENGTH_SHORT).show();
    }
}
