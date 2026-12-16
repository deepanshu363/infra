import { Button, Row } from 'react-bootstrap';
import { DESTROY_SERVER, REBOOT_SERVER, RECONFIGURE_SERVER } from '../../../redux/slices/servers';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MdBuild, MdCached, MdDelete, MdList } from 'react-icons/md';
import { NoPermission } from '../../Auth/NoPermission';
import { ServerAction } from './ServerAction';
import { DESTROY_SERVER_API } from '../../../redux/epics/servers/destroyServerEpic';
import { REBOOT_SERVER_API } from '../../../redux/epics/servers/rebootServerEpic';
import { RECONFIGURE_SERVER_API } from '../../../redux/epics/servers/reconfigureServerEpic';
import {
  SHOW_CONFIRMATION_MODAL,
  SHOW_PRODUCT_SERVER_LOGS_MODAL,
} from '../../../redux/slices/modals';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithDisabled } from '../../Common/Form/WithDisabled';
import { WithHover } from '../../Utility/WithHover';

/**
 * A the list of server actions
 */
export const ServerActions = () => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  const serverId = useAppSelector(state => state.servers.server.ServerId);
  return (
    <ShowIf value={state => !!state.servers.server.Url}>
      <div style={{ margin: '0 15px' }}>
        <h4>
          <WithHover triggerStyle={{ marginRight: 5 }} style={{ top: 30, left: 30 }}>
            <div>
              <p>
                <strong>Server actions</strong>
              </p>
              <p>
                Using the below buttons, you can get additional information about your product's
                server and perform various actions on it
              </p>
            </div>
          </WithHover>
          Server Actions
        </h4>
        <WithDisabled selector={state => state.servers.managing}>
          <Row style={{ display: 'flex', flexWrap: 'wrap' }}>
            <ServerAction help="View the logs generated during the provisioning and configuration of this product's server">
              <Button
                variant="primary"
                style={{ marginBottom: 5, width: '100%' }}
                onClick={() =>
                  dispatch(
                    SHOW_PRODUCT_SERVER_LOGS_MODAL({
                      type: 'product',
                      id: productId,
                    }),
                  )
                }
              >
                <MdList /> View logs
              </Button>
            </ServerAction>
            <ServerAction help="Reload the application configuration without rebooting the server">
              <NoPermission
                apis={[RECONFIGURE_SERVER_API]}
                productId={productId}
                item="this server"
                style={{ margin: '0 0 5px 0', fontSize: 12 }}
              />
              <IfAllowed api={RECONFIGURE_SERVER_API} productId={productId}>
                <Button
                  variant="primary"
                  style={{ marginBottom: 5, width: '100%' }}
                  onClick={() => dispatch(RECONFIGURE_SERVER({ ServerId: serverId }))}
                >
                  <MdBuild /> Reconfigure
                </Button>
              </IfAllowed>
            </ServerAction>
            <ServerAction help="Perform a cold reboot of the virtual machine that hosts your build server">
              <NoPermission
                apis={[REBOOT_SERVER_API]}
                productId={productId}
                item="this server"
                style={{ margin: '0 0 5px 0', fontSize: 12 }}
              />
              <IfAllowed api={REBOOT_SERVER_API} productId={productId}>
                <Button
                  variant="danger"
                  style={{ marginBottom: 5, width: '100%' }}
                  onClick={() =>
                    dispatch(
                      SHOW_CONFIRMATION_MODAL({
                        title: 'Reboot server',
                        message: (
                          <div>
                            <p>You are about to perform a cold reboot on the selected server.</p>
                            This action cannot be undone!
                          </div>
                        ),
                        callback: () => REBOOT_SERVER({ ServerId: serverId }),
                      }),
                    )
                  }
                >
                  <MdCached /> Reboot
                </Button>
              </IfAllowed>
            </ServerAction>
            <ServerAction help="Delete the virtual machine that hosts your build server">
              <NoPermission
                apis={[DESTROY_SERVER_API]}
                productId={productId}
                item="this server"
                style={{ margin: '0 0 5px 0', fontSize: 12 }}
              />
              <IfAllowed api={DESTROY_SERVER_API} productId={productId}>
                <Button
                  variant="danger"
                  style={{ marginBottom: 5, width: '100%' }}
                  onClick={() =>
                    dispatch(
                      SHOW_CONFIRMATION_MODAL({
                        title: 'Destroy server',
                        message: (
                          <div>
                            <p>You are about to destroy the selected server.</p>
                            This action cannot be undone!
                          </div>
                        ),
                        callback: () => DESTROY_SERVER({ ServerId: serverId }),
                      }),
                    )
                  }
                >
                  <MdDelete /> Destroy
                </Button>
              </IfAllowed>
            </ServerAction>
          </Row>
        </WithDisabled>
        <hr />
      </div>
    </ShowIf>
  );
};
