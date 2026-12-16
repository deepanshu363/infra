import {
  FETCH_TEMPLATES,
  RESET_SERVER,
  SET_TEMPLATE_NAME,
  SET_TEMPLATE_VERSION,
  SET_VM_ACTIVE,
} from '../../../../redux/slices/servers';
import { BoolControl } from '../../../Common/Form/BoolControl';
import { Message } from '../Actions/Message';
import { ProxyForm } from '../../../Common/Form/ProxyForm';
import { SelectControl } from '../../../Common/Form/SelectControl';
import { selectTemplateByName } from '../../../Product/Server/ServerForm';
import { ShowIf } from '../../../Utility/Show';
import { Template } from '../../../../redux/slices/servers/types';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { VmSizes } from '../../../Product/Server/VmSizes';
import { WithDisabled } from '../../../Common/Form/WithDisabled';
import { WithLabel } from '../../../Common/Form/WithLabel';
import { WithLoading } from '../../../Utility/WithLoading';

export const ProvisionForm = () => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  useEffect(() => {
    dispatch(FETCH_TEMPLATES());
    dispatch(RESET_SERVER());
  }, [dispatch]);
  return (
    <WithLoading
      what="templates"
      selector={state => state.servers.fetchingTemplates}
      error={state => state.servers.error}
    >
      <Message action="Update" />
      <ProxyForm disabled={state => state.servers.managing}>
        <SelectControl
          mode="Select"
          name="Template name"
          set={SET_TEMPLATE_NAME}
          groups={[{ selector: state => state.servers.templates }]}
          selector={state => state.servers.server.TemplateName}
          label={(t: Template) => t.Name}
          value={(t: Template) => t.Name}
        />
        <WithDisabled selector={state => !state.servers.server.TemplateName}>
          <SelectControl
            mode="Select"
            name="Template version"
            set={SET_TEMPLATE_VERSION}
            groups={[
              {
                label: 'Released templates',
                selector: state => selectTemplateByName(state)?.Released || [],
              },
              {
                label: 'Snapshot templates',
                selector: state => selectTemplateByName(state)?.Snapshots || [],
              },
            ]}
            selector={state => state.servers.server.TemplateVersion}
            label={(v: string) => v}
            value={(v: string) => v}
          />
          <WithDisabled selector={state => !state.servers.server.TemplateVersion}>
            <WithLabel name="VM size">
              <VmSizes selector={state => state.servers.selectedServers} />
            </WithLabel>
          </WithDisabled>
        </WithDisabled>
        <ShowIf value={!Boolean(productId)}>
          <BoolControl
            name="Active"
            selector={state => state.servers.server.Active}
            set={SET_VM_ACTIVE}
          />
        </ShowIf>
      </ProxyForm>
    </WithLoading>
  );
};
