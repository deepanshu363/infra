import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

export const WithDependencies = ({ children }: WithChildrenProps) => {
  const haveDependencies = useAppSelector(state => {
    const dependencies = state.build.report.data.Dependencies;
    return dependencies.Upstream + dependencies.Downstream > 0;
  });
  if (haveDependencies) {
    return <>{children}</>;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no dependencies to display.
      </Message>
    );
  }
};
