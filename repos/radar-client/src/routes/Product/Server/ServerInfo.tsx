import { ConfluenceLink } from '../../Common/ConfluenceLink';
import { help } from './ServerInfo.help';
import { IfDisallowed } from '../../Auth/IfAllowed';
import { PROVISION_SERVER_API } from '../../../redux/epics/servers/provisionServerEpic';
import { ServerUrl } from './ServerUrl';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithHover } from '../../Utility/WithHover';
import { WithLabel } from '../../Common/Form/WithLabel';

/**
 * Displays the current server information for a product
 */
export const ServerInfo = () => {
  const productId = useAppSelector(state => state.product.id);
  const status = useAppSelector(state => state.servers.server.Status);
  return (
    <div style={{ margin: '15px 15px 0' }}>
      <h4>
        <WithHover triggerStyle={{ marginRight: 5 }} style={{ top: 30, left: 30 }}>
          {help.info}
        </WithHover>
        Server Info
      </h4>
      <WithLabel name="Server URL" help={help.url}>
        <div style={{ margin: 7 }}>
          <ServerUrl />
        </div>
      </WithLabel>
      <WithLabel name="Server status" help={help.status}>
        <div style={{ margin: 7 }}>
          {status || (
            <>
              <div>The product's dedicated server is unavailable.</div>
              <IfDisallowed api={PROVISION_SERVER_API} productId={productId}>
                <ConfluenceLink url="CONTACT_US">
                  Click here to open a support ticket
                </ConfluenceLink>{' '}
                to request a new dedicated server.
              </IfDisallowed>
            </>
          )}
        </div>
      </WithLabel>
      <hr />
    </div>
  );
};
