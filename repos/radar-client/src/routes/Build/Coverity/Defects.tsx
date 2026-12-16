import { CoverityDefect } from '../../../redux/slices/build/types';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';

export const Defects = () => (
  <MemoryTable<CoverityDefect>
    id="coverity defects"
    help={true}
    columns={builder =>
      builder
        .INTEGER({ field: 'Cid' })
        .STRING({ field: 'File', style: { wordBreak: 'break-word' } })
        .STRING({ field: 'Severity' })
        .STRING({ field: 'Category' })
        .STRING({ field: 'Type', style: { wordBreak: 'break-word' } })
        .STRING({ field: 'Impact' })
        .STRING({ field: 'Classification' })
    }
    selectors={{
      data: state => state.build.coverity.data[state.build.coverity.selected].DefectsList,
      error: state => state.build.coverity.error,
      fetching: state => state.build.coverity.fetching,
    }}
  />
);
