// Save as LearningProgress.jsx in the same folder as ProfilePage.jsx.
// Make these ids match what your backend saves.
const CATALOG = {
  Sorting: ["bubble-sort", "selection-sort", "insertion-sort", "merge-sort", "quick-sort"],
  Searching: ["binary-search", "linear-search"],
  "Data structures": ["stack", "queue", "linked-list"],
  "Trees and graphs": ["binary-search-tree", "bfs", "dfs", "dijkstra"],
};

const toName = (id) =>
  id === "bfs" || id === "dfs" || id === "dijkstra"
    ? id.toUpperCase()
    : id.split("-").map((w) => w.charAt(0).toUpperCase() + w.slice(1)).join(" ");

function Visualizers({ done }) {
  const completed = new Set(done);
  const known = Object.values(CATALOG).flat();
  const extra = [...completed].filter((id) => !known.includes(id));
  const groups = Object.entries(CATALOG);
  if (extra.length) groups.push(["Other", extra]);
  const total = known.length + extra.length;
  const percent = Math.round((completed.size / total) * 100);

  return (
    <div className="card p-5 md:p-6">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="text-body text-ink-muted">
          <span className="font-mono text-h2 font-bold text-ink">{completed.size}</span>{" "}
          of {total} visualizers completed
        </p>
        <span className="font-mono text-h3 font-semibold text-accent">{percent}%</span>
      </div>
      <progress
        value={completed.size}
        max={total}
        aria-label="Visualizers completed"
        className="mt-3 block h-2 w-full overflow-hidden rounded-full [&::-webkit-progress-bar]:bg-sunken [&::-webkit-progress-value]:bg-accent [&::-moz-progress-bar]:bg-accent"
      />

      <dl className="mt-6 divide-y divide-line border-t border-line">
        {groups.map(([group, ids]) => (
          <div key={group} className="grid gap-2 py-4 sm:grid-cols-[11rem_1fr]">
            <dt className="text-caption font-medium text-ink">
              {group}
              <span className="ml-2 font-mono text-ink-faint">
                {ids.filter((id) => completed.has(id)).length}/{ids.length}
              </span>
            </dt>
            <dd className="flex flex-wrap gap-2">
              {ids.map((id) => (
                <span
                  key={id}
                  className={`rounded-full border px-3 py-1 text-caption ${
                    completed.has(id)
                      ? "border-state-sorted text-ink"
                      : "border-dashed border-line-strong text-ink-faint"
                  }`}
                >
                  {completed.has(id) && <span aria-hidden="true">✓ </span>}
                  {toName(id)}
                  <span className="sr-only">
                    {completed.has(id) ? ", completed" : ", not completed"}
                  </span>
                </span>
              ))}
            </dd>
          </div>
        ))}
      </dl>
    </div>
  );
}

function Stat({ label, value }) {
  return (
    <div className="card p-4">
      <p className="text-caption text-ink-muted">{label}</p>
      <p className="mt-1 font-mono text-h2 font-bold text-ink">{value}</p>
    </div>
  );
}

export default function LearningProgress({ progress, unavailable }) {
  if (!progress) {
    return (
      <p className="text-caption text-ink-muted" role="status">
        {unavailable
          ? "Progress statistics are not available yet."
          : "Loading progress..."}
      </p>
    );
  }

  const { completedVisualizers: done, challengesMastered, overallMastery } = progress;

  return (
    <div className="space-y-3">
      <Visualizers done={Array.isArray(done) ? done : []} />
      <div className="grid gap-3 sm:grid-cols-2">
        {challengesMastered != null && (
          <Stat label="Challenges mastered" value={Array.isArray(challengesMastered) ? challengesMastered.length : challengesMastered} />
        )}
        {overallMastery != null && (
          <Stat label="Overall mastery" value={`${overallMastery}%`} />
        )}
      </div>
    </div>
  );
}