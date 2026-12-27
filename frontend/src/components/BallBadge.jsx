export function getBallVariantClass(ball) {
  if (!ball) return 'kb-ball-dot';
  if (ball.wicket) return 'kb-ball-wicket';
  if (ball.extraType && ball.extraType !== 'NONE') return 'kb-ball-extra';
  if (ball.runsOffBat === 6) return 'kb-ball-six';
  if (ball.runsOffBat === 4) return 'kb-ball-four';
  if (ball.runsOffBat === 0) return 'kb-ball-dot';
  return 'kb-ball-run';
}

export default function BallBadge({ ball, size = 'md' }) {
  const variant = getBallVariantClass(ball);
  const sizeClass = size === 'sm' ? 'kb-ball-sm' : '';
  const title = ball.wicket
    ? `Wicket (${ball.wicketType || 'Out'})`
    : ball.extraType && ball.extraType !== 'NONE'
      ? `${ball.extraType} (+${ball.totalRuns})`
      : `${ball.runsOffBat} run(s)`;

  return (
    <span className={`kb-ball ${sizeClass} ${variant}`} title={title}>
      {ball.displayToken}
    </span>
  );
}
