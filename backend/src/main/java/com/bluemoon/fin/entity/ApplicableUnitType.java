package com.bluemoon.fin.entity;

/**
 * Loại không gian áp dụng trong chính sách tính phí (UC-FIN-002).
 * Khớp giá trị với UnitType của phân hệ HOM nhưng tách package để không phụ thuộc Entity chéo.
 */
public enum ApplicableUnitType {
    APARTMENT,
    PENTHOUSE,
    KIOSK
}
