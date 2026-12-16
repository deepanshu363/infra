import { ExternalLink } from '../../Utility/ExternalLink';
import { GitSha } from '../Common/GitSha';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { QwietAiScan } from '../../../redux/slices/build/types';

export const Scans = () => (
  <MemoryTable<QwietAiScan>
    id="qwiet ai scans"
    help={true}
    columns={builder =>
      builder
        .STRING({ field: 'AppName' })
        .NULLABLE_STRING({ field: 'Branch' })
        .STRING({
          field: 'SourceCode',
          human: 'Commit',
          render: row => <GitSha commit={row.SourceCode} />,
        })
        .DATE({ field: 'Timestamp' })
        .STRING({
          field: 'Url',
          render: row => (
            <ExternalLink icon href={row.Url}>
              Open scan page
            </ExternalLink>
          ),
        })
    }
    selectors={{
      data: state => state.build.qwietAi.data,
      error: state => state.build.qwietAi.error,
      fetching: state => state.build.qwietAi.fetching,
    }}
  />
);
