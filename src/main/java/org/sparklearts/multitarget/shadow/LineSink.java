package org.sparklearts.multitarget.shadow;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/** Turns a process output stream into text lines for a {@code Consumer<String>} (for example the Gradle console). */
public final class LineSink extends OutputStream {

	private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
	private final Consumer<String> lines;

	public LineSink(Consumer<String> lines) {
		this.lines = lines;
	}

	@Override public void write(int b) {
		if (b == '\n') {
			flushLine();
		} else if (b != '\r') {
			buffer.write(b);
		}
	}

	@Override public void flush() {
		if (buffer.size() > 0)
			flushLine();
	}

	private void flushLine() {
		lines.accept(buffer.toString(StandardCharsets.UTF_8));
		buffer.reset();
	}
}
