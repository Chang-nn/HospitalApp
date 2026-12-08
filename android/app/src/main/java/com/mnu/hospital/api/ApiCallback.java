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

/**
 * 모든 화면이 함께 쓰는 Retrofit 응답 처리기.
 *
 * <p>2xx 는 {@link #onSuccess(Object)}, 401 은 로그인 화면으로 이동, 그 밖의 오류는
 * {@link #onError(ErrorResponse.Error)}, 연결 실패는 "서버에 연결할 수 없습니다." 를 보여 준다.
 * 화면이 이미 닫히고 있으면 아무것도 하지 않는다.</p>
 *
 * @param <T> 성공 응답 본문 타입
 */
public abstract class ApiCallback<T> implements Callback<T> {
    /** 결과를 보여 줄 화면 */
    protected final Activity activity;

    /**
     * @param activity 결과를 보여 줄 화면 (Toast·화면 이동에 쓴다)
     */
    protected ApiCallback(Activity activity) {
        this.activity = activity;
    }

    /**
     * 성공(2xx) 응답을 받았을 때 불린다.
     *
     * @param body 응답 본문
     */
    public abstract void onSuccess(T body);

    /** 결과와 상관없이 응답(또는 연결 실패)이 오면 가장 먼저 불린다. 로딩 표시 끄기 등에 재정의한다. */
    public void onComplete() {
    }

    /**
     * 401 이 아닌 오류 응답을 받았을 때 불린다. 기본 동작은 서버 message 를 Toast 로 보여 주는 것이다.
     *
     * @param error 서버가 보낸 code·message (읽을 수 없으면 SERVER_ERROR)
     */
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
