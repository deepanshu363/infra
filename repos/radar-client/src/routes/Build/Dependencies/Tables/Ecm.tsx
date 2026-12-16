import { MemoryTable } from '../../../Common/MemoryTable/MemoryTable';
import { OPEN_URL } from '../../../../redux/actions/url';
import { EcmDependency } from '../../../../redux/slices/build/types';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Ecm = () => {
  const action = (row: EcmDependency) => OPEN_URL(row.Link);
  const selected = useAppSelector(state => state.build.dependencies.selected === 'EcmDependencies');
  if (!selected) {
    return null;
  } else {
    return (
      <MemoryTable<EcmDependency>
        id="ecm dependencies"
        help={true}
        selectors={{
          data: state => state.build.dependencies.data.EcmDependencies,
          fetching: state => state.build.dependencies.fetching,
          error: state => state.build.dependencies.error,
        }}
        columns={builder =>
          builder
            .STRING({ field: 'EcmProjectName', human: 'Project', action })
            .STRING({ field: 'EcmVersion', human: 'Version', action })
            .STRING({ field: 'EcmBuildNumber', human: 'Build', action })
            .STRING({ field: 'EcmPackageNumber', human: 'Package', action })
            .DATE({ field: 'TimeStamp', human: 'Timestamp', action })
        }
      />
    );
  }
};
