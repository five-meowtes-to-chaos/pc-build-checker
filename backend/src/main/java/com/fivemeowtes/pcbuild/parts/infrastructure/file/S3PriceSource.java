package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/** Lambda가 저장하는 버킷 (collector/aws_handler.py). prices/날짜/batch-1.json이 있다. */
class S3PriceSource implements PriceSource {

	private final S3Client s3;

	private final String bucket;

	S3PriceSource(S3Client s3, String bucket) {
		this.s3 = s3;
		this.bucket = bucket;
	}

	/** 키를 코드나 설정에 적지 않는다. 서버에 붙인 IAM 역할을 쓴다. */
	static S3PriceSource inSeoul(String bucket) {
		S3Client s3 = S3Client.builder()
			.region(Region.AP_NORTHEAST_2)
			.httpClientBuilder(UrlConnectionHttpClient.builder())
			.overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(20)))
			.build();
		return new S3PriceSource(s3, bucket);
	}

	@Override
	public List<String> find(LocalDate day) {
		return s3.listObjectsV2(request -> request.bucket(bucket).prefix("prices/" + day + "/batch-"))
			.contents()
			.stream()
			.map(S3Object::key)
			.toList();
	}

	@Override
	public String read(String file) {
		return s3.getObjectAsBytes(request -> request.bucket(bucket).key(file)).asUtf8String();
	}

}
