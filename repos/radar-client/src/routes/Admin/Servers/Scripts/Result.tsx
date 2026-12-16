import { Server } from '../../../../redux/slices/servers/types';
import { useAppSelector } from '../../../../hooks/useSelector';

type ResultProps = {
  server: Server;
};

/**
 * Displays the execution result for a single server
 *
 * @param props The component props
 * @param props.server The server for which to display the result
 */
export const Result = ({ server }: ResultProps) => {
  const result = useAppSelector(state =>
    state.scripts.results.success.find(r => r.productId === server.ProductId),
  );
  if (result?.error) {
    return <span className="text-danger">{result.error}</span>;
  } else if (result?.result) {
    return <span className="text-success">{result.result}</span>;
  } else {
    return <span className="text-body">Unknown</span>;
  }
};
