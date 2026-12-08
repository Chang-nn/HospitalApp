// 담당: 고영창 (공통) | 화면 사이 Intent extra 이름 (공통 계약 13장). 값은 long.
package com.mnu.hospital.api;

/** 화면 사이에 넘기는 Intent extra 이름 모음. 값은 모두 long 이다. */
public final class Extras {
    /** AnalysisResultView(②) → ScheduleView(③). 없으면 진료과 직접 선택. */
    public static final String DEPARTMENT_ID = "departmentId";
    /** ScheduleView(③) → ReservationView(④). 없으면 내 예약 목록. */
    public static final String SLOT_ID = "slotId";

    private Extras() {
    }
}
