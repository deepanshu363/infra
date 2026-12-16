import { Action } from '../../../../redux/slices/build/types';
import { Link } from './Link';
import { useAppSelector } from '../../../../hooks/useSelector';

type BuildProps = {
  build?: Action['Build'];
};

export const Build = ({ build }: BuildProps) => {
  const buildRecordId = useAppSelector(state => state.build.report.data.BuildRecordID);
  if (!build) {
    return <>N/A</>;
  } else if (build.BuildRecordId === buildRecordId) {
    return <>This build</>;
  } else {
    return <Link build={build} />;
  }
};
