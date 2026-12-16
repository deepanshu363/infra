import { MemoryTable } from '../../../Common/MemoryTable/MemoryTable';
import { OPEN_URL } from '../../../../redux/actions/url';
import { OrbitDependency } from '../../../../redux/slices/build/types';
import { useAppSelector } from '../../../../hooks/useSelector';
import { valueClassName } from '../../../../styles/build';

export const Upstream = () => {
  const action = (row: OrbitDependency) => OPEN_URL(row.Link);
  const selected = useAppSelector(
    state => state.build.dependencies.selected === 'UpstreamOrbitDependencies',
  );
  if (!selected) {
    return null;
  } else {
    return (
      <MemoryTable<OrbitDependency>
        id="upstream orbit dependencies"
        help={true}
        selectors={{
          data: state => state.build.dependencies.data.UpstreamOrbitDependencies,
          fetching: state => state.build.dependencies.fetching,
          error: state => state.build.dependencies.error,
        }}
        columns={builder =>
          builder
            .STRING({ field: 'ProductLongName', human: 'Product', action })
            .STRING({ field: 'ComponentLongName', human: 'Component', action })
            .STRING({ field: 'ComponentVersion', human: 'Version', action })
            .STRING({ field: 'BuildNumber', human: 'Build', action })
            .STRING({ field: 'Type', action })
            .STRING({
              field: 'BuildMilestone',
              human: 'Milestone',
              render: row => (
                <span className={valueClassName(row.BuildMilestone)}>{row.BuildMilestone}</span>
              ),
              action,
            })
            .DATE({ field: 'TimeStamp', human: 'Timestamp', action })
        }
      />
    );
  }
};
