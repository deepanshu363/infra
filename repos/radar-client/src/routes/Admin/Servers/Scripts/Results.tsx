import { arrayEqualByProp } from '../../../../utilities/comparators';
import { Col, Row } from 'react-bootstrap';
import { MdCheckCircle } from 'react-icons/md';
import { Result } from './Result';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the script execution results for all servers
 */
export const Results = () => {
  const servers = useAppSelector(
    state => state.servers.selectedServers,
    arrayEqualByProp('ProductId'),
  );
  return (
    <div>
      <h4 className="text-primary" style={{ marginTop: 0, marginBottom: 20 }}>
        <MdCheckCircle /> The script has been executed
      </h4>
      <div data-testid="script-execution-results">
        {servers.map(server => (
          <Row key={server.ProductId}>
            <Col md={4}>{server.ProductLongName}</Col>
            <Col md={8}>
              <Result key={server.ProductId} server={server} />
            </Col>
          </Row>
        ))}
      </div>
    </div>
  );
};
