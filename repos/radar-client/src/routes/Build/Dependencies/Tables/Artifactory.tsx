import { ArtifactoryDependency } from '../../../../redux/slices/build/types';
import { MemoryTable } from '../../../Common/MemoryTable/MemoryTable';
import { OPEN_URL } from '../../../../redux/actions/url';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Artifactory = () => {
  const action = (row: ArtifactoryDependency) => OPEN_URL(row.Url + '/' + row.Root);
  const selected = useAppSelector(
    state => state.build.dependencies.selected === 'ArtifactoryDependencies',
  );
  if (!selected) {
    return null;
  } else {
    return (
      <MemoryTable<ArtifactoryDependency>
        id="artifactory dependencies"
        help={true}
        selectors={{
          data: state => state.build.dependencies.data.ArtifactoryDependencies,
          fetching: state => state.build.dependencies.fetching,
          error: state => state.build.dependencies.error,
        }}
        columns={builder =>
          builder
            .STRING({ field: 'Id', action })
            .STRING({ field: 'Root', action })
            .STRING({
              field: 'Files',
              render: row => (
                <ul key={row.Id} style={{ margin: 0, paddingLeft: 10 }}>
                  {row.Files.map((file, i) => (
                    <li key={i}>{file}</li>
                  ))}
                </ul>
              ),
              action,
            })
            .DATE({ field: 'Timestamp', action })
        }
      />
    );
  }
};
