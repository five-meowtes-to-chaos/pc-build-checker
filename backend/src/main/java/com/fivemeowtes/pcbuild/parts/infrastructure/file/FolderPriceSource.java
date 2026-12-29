package com.fivemeowtes.pcbuild.parts.infrastructure.file;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** collector/data 폴더. 날짜 폴더 아래에 batch-1.json이 있다. */
class FolderPriceSource implements PriceSource {

	private final Path folder;

	FolderPriceSource(Path folder) {
		this.folder = folder;
	}

	@Override
	public List<String> find(LocalDate day) throws IOException {
		Path dayFolder = folder.resolve(day.toString());
		List<String> found = new ArrayList<>();
		if (Files.isDirectory(dayFolder)) {
			try (DirectoryStream<Path> files = Files.newDirectoryStream(dayFolder, "batch-*.json")) {
				files.forEach(file -> found.add(file.toString()));
			}
		}
		return found;
	}

	@Override
	public String read(String file) throws IOException {
		return Files.readString(Path.of(file));
	}

}
