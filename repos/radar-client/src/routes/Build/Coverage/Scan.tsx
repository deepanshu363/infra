import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';
import { ExternalLink } from '../../Utility/ExternalLink';
import { Card } from '../Common/Card';
import { Cell } from '../Common/Cell';

type ScanProps = {
  index: number;
};

export const Scan = ({ index }: ScanProps) => {
  const scan = useAppSelector(state => state.build.coverage.data[index], shallowEqual);
  return (
    <Card title={scan.CoverageType}>
      <Cell title="Tool">
        {scan.CoverageTool} {scan.CoverageToolVersion}
      </Cell>
      <Cell title="Function Coverage">{scan.FunctionCoverage}%</Cell>
      <Cell title="Uncovered Functions">{scan.UncoveredFunctions}</Cell>
      <Cell title="Decision Coverage">{scan.DecisionCoverage}%</Cell>
      <Cell title="Uncovered Decisions">{scan.UncoveredDecision}</Cell>
      <Cell title="Scan URL" className="border-bottom border-gray">
        <ExternalLink icon href={scan.URL}>
          Open
        </ExternalLink>
      </Cell>
    </Card>
  );
};
