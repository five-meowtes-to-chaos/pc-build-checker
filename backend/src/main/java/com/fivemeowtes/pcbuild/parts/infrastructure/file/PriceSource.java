package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** 수집 파일을 두는 곳. 내 컴퓨터에서는 폴더, 서버에서는 S3다. */
interface PriceSource {

	/** 그날 수집 파일들. 없으면 빈 목록 */
	List<String> find(LocalDate day) throws IOException;

	String read(String file) throws IOException;

}
