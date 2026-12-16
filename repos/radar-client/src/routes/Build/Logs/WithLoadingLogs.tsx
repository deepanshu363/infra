import AnimatedEllipses from '../../Common/AnimatedEllipses';
import { ArtifactoryLink } from './ArtifactoryLink';
import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

/**
 * Displays a loading, error or no logs message depending on
 * the status of request to load the log. Alternatively displays
 * the actual log, if it was loaded successfully.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithLoadingLogs = ({ children }: WithChildrenProps) => {
  const fetching = useAppSelector(
    state => !state.build.report.data.BuildRecordID || state.logs.fetching,
  );
  const error = useAppSelector(state => state.logs.error);
  const haveLogs = useAppSelector(state => state.logs.logs.trim().length > 0);
  if (fetching) {
    return (
      <div className="text-secondary" style={{ margin: 15 }}>
        <i>
          Loading console log
          <AnimatedEllipses />
        </i>
      </div>
    );
  } else if (error) {
    return (
      <>
        <Message variant="danger" style={{ margin: 15 }}>
          <p>An error occurred while loading the console log.</p>
          <small>{error}</small>
        </Message>
        <ArtifactoryLink />
      </>
    );
  } else if (!haveLogs) {
    return (
      <>
        <Message variant="info" style={{ margin: 15 }}>
          There are no logs to display.
        </Message>
        <ArtifactoryLink />
      </>
    );
  } else {
    return <>{children}</>;
  }
};
