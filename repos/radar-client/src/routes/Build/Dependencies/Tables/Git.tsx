import { GitCheckout } from '../../../../redux/slices/build/types';
import { GitSha } from '../../Common/GitSha';
import { MemoryTable } from '../../../Common/MemoryTable/MemoryTable';
import { QwietAiScans } from './Columns/QwietAiScans';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Git = () => {
  const selected = useAppSelector(state => state.build.dependencies.selected === 'GitCheckouts');
  if (!selected) {
    return null;
  } else {
    return (
      <MemoryTable<GitCheckout>
        id="git checkouts"
        help={true}
        selectors={{
          data: state => state.build.dependencies.data.GitCheckouts,
          fetching: state => state.build.dependencies.fetching,
          error: state => state.build.dependencies.error,
        }}
        columns={builder =>
          builder
            .STRING({ field: 'GithubInstanceName', human: 'GitHub instance' })
            .STRING({ field: 'Path', human: 'Repository' })
            .NULLABLE_STRING({ field: 'Branch' })
            .STRING({
              field: 'Hash',
              human: 'Commit',
              render: row => <GitSha commit={row} />,
            })
            .VIRTUAL({
              header: () => 'Qwiet Ai',
              render: row => <QwietAiScans checkout={row} />,
              style: { width: 'unset' },
            })
        }
      />
    );
  }
};
