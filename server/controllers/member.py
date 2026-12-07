"""담당: 고영창 ① | 회원 관리 — MemberController (공통 계약 9장 ①) — 빈 자리"""
from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from errors import json_body, not_implemented

bp = Blueprint("member", __name__)


class MemberController:
    @staticmethod
    def sign_up(login_id, password) -> None:
        raise not_implemented()

    @staticmethod
    def login(login_id, password) -> dict:
        raise not_implemented()

    @staticmethod
    def withdraw(confirm_password) -> None:
        raise not_implemented()


@bp.post("/members")
def _route_sign_up():
    body = json_body()
    MemberController.sign_up(body.get("loginId"), body.get("password"))
    return jsonify({"success": True}), 201


@bp.post("/auth/login")
def _route_login():
    body = json_body()
    return jsonify(MemberController.login(body.get("loginId"), body.get("password")))


@bp.post("/members/me/withdraw")
@jwt_required()
def _route_withdraw():
    body = json_body()
    MemberController.withdraw(body.get("confirmPassword"))
    return jsonify({"success": True})
