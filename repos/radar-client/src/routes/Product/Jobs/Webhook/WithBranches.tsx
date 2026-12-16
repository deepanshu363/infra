import { Branches } from './Branches';
import { Message } from '../../../Common/Message';
import { useAppSelector } from '../../../../hooks/useSelector';
import { WithChildrenProps } from '../../../Utility/WithChildrenProps';

export const WithBranches = ({ children }: WithChildrenProps) => {
  const isMultiBranch = useAppSelector(
    state => state.jobs.jobs.data.find(j => j.Id === state.webhook.id)?.Type === 'mb pipeline',
  );
  const haveBranches = useAppSelector(state => state.jobs.branches.data.length > 0);
  if (isMultiBranch) {
    if (!haveBranches) {
      return <Message variant="danger">No branches available.</Message>;
    } else {
      return (
        <>
          <Branches />
          {children}
        </>
      );
    }
  } else {
    return <>{children}</>;
  }
};
