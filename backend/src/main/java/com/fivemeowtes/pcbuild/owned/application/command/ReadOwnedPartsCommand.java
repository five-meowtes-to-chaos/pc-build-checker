package com.fivemeowtes.pcbuild.owned.application.command;

/** 스크린샷 읽기. 시스템 정보와 작업 관리자 그림 2장 (API 초안 v0.3 3-9). */
public record ReadOwnedPartsCommand(Image systemInfo, Image taskManager) {

	/**
	 * 올린 그림 한 장. 메모리에만 두고 저장하지 않는다 (05 P16).
	 *
	 * @param mediaType image/png, image/jpeg 같은 종류
	 */
	public record Image(byte[] data, String mediaType) {

		public boolean isEmpty() {
			return data == null || data.length == 0;
		}

	}

}
