import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { useAppSelector } from '../../../hooks/useSelector';
import { VerdirFailure } from '../../../redux/slices/build/types';

export const Failures = () => {
  const failures = useAppSelector(state => state.build.verdir.data.FailureList.length > 0);
  if (!failures) {
    return null;
  } else {
    return (
      <MemoryTable<VerdirFailure>
        columns={builder => builder.STRING({ field: 'FilePath' }).STRING({ field: 'Error' })}
        id="failures"
        help={true}
        selectors={{
          data: state => state.build.verdir.data.FailureList,
          error: () => '',
          fetching: () => false,
        }}
      />
    );
  }
};
