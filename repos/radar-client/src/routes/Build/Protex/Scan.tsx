import { Card } from '../Common/Card';
import { Cell } from '../Common/Cell';
import { ExternalLink } from '../../Utility/ExternalLink';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

type ScanProps = {
  index: number;
};

export const Scan = ({ index }: ScanProps) => {
  const scan = useAppSelector(state => state.build.protex.data[index], shallowEqual);
  return (
    <Card title={`Scan #${index + 1}`}>
      <Cell title="Project id">{scan.ProjectID}</Cell>
      <Cell title="Repository">{scan.RepoScanned}</Cell>
      <Cell title="Files analyzed">{scan.FilesAnalyzed}</Cell>
      <Cell title="Files skipped">{scan.FilesSkipped}</Cell>
      <Cell title="Total components">{scan.TotalComponents}</Cell>
      <Cell title="Discovered components">{scan.DiscoveredComponents}</Cell>
      <Cell title="No discoveries">{scan.NoDiscoveries}</Cell>
      <Cell title="Pending id">{scan.PendingID}</Cell>
      <Cell title="Pending review">{scan.PendingReview}</Cell>
      <Cell title="Total licenses">{scan.TotalLicenses}</Cell>
      <Cell title="License violations">{scan.LicenseViolations}</Cell>
      <Cell title="Scan URL" className="border-bottom border-gray">
        <ExternalLink icon href={scan.URL}>
          Open
        </ExternalLink>
      </Cell>
    </Card>
  );
};
