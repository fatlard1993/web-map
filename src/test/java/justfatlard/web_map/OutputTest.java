package justfatlard.web_map;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The writer runs its jobs in order, survives one that fails, and still runs what is queued while it stops. */
class OutputTest {
	@TempDir
	Path root;

	@Test
	void writesInOrderAndSurvivesAFailure() throws Exception {
		Output output = new Output(root);
		List<Integer> ran = Collections.synchronizedList(new ArrayList<>());
		output.later("one", () -> ran.add(1));
		output.later("fail", () -> { throw new IllegalStateException("on purpose"); });
		output.later("two", () -> ran.add(2));
		output.writeLater("a/b/c.json", "first");
		output.writeLater("a/b/c.json", "second");
		output.submit(() -> null).get(5, TimeUnit.SECONDS);
		assertEquals(List.of(1, 2), ran, "jobs should run in the order given, and one failing should not stop the rest");
		assertEquals("second", Files.readString(root.resolve("a/b/c.json")), "the last write queued should be the one that lands");
		assertFalse(Files.exists(root.resolve("a/b/c.json.tmp")), "no temporary file should be left behind");
		output.close(5);
	}

	@Test
	void submitAnswersWithTheResultOrTheFailure() throws Exception {
		Output output = new Output(root);
		assertEquals(42, output.submit(() -> 42).get(5, TimeUnit.SECONDS), "submit should answer with what the job returned");
		ExecutionException thrown = assertThrows(ExecutionException.class,
			() -> output.submit(() -> { throw new java.io.IOException("disk full"); }).get(5, TimeUnit.SECONDS), "a failing job should fail its answer");
		assertInstanceOf(java.io.IOException.class, thrown.getCause(), "the answer should carry the job's own exception");
		output.close(5);
	}

	@Test
	void aJobQueuedAfterCloseStillRuns() throws Exception {
		Output output = new Output(root);
		output.close(5);
		List<String> ran = new ArrayList<>();
		output.later("late", () -> ran.add("late"));
		assertEquals(List.of("late"), ran, "a job queued while stopping should run on the caller rather than be dropped");
		output.later("late failure", () -> { throw new IllegalStateException("on purpose"); });
		output.writeLater("late.json", "still written");
		assertEquals("still written", Files.readString(root.resolve("late.json")), "a late job failing should be logged, not thrown at the caller");
	}

	@Test
	void writeRemakesADeletedFolder() throws Exception {
		Output output = new Output(root.resolve("served"));
		output.write("tiles/x.json", "1");
		Files.delete(root.resolve("served/tiles/x.json"));
		Files.delete(root.resolve("served/tiles"));
		Files.delete(root.resolve("served"));
		output.write("tiles/x.json", "2");
		assertEquals("2", Files.readString(root.resolve("served/tiles/x.json")), "a write should make its folder again if someone deleted it");
		output.close(5);
	}
}
