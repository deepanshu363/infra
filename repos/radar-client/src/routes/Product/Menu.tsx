import { FaBolt, FaCogs, FaDocker, FaKey, FaServer } from 'react-icons/fa';
import { FaVault } from 'react-icons/fa6';
import { MdNotificationsActive, MdSettingsSuggest } from 'react-icons/md';
import { Tab } from '../Utility/Tab';
import { Tabs } from '../Utility/Tabs';

export const Menu = () => {
  return (
    <Tabs>
      <Tab icon={<FaServer />} target={`/Server`} />
      <Tab icon={<FaCogs />} target={`/Jobs`} />
      <Tab icon={<FaKey />} target={`/Permissions`} />
      <Tab icon={<FaVault />} target={`/Vault`} />
      <Tab icon={<FaBolt />} target={`/Triggers`} />
      <Tab icon={<FaDocker />} target={`/Docker`} />
      <Tab icon={<MdNotificationsActive />} target={`/Notifications`} />
      <Tab icon={<MdSettingsSuggest />} target={`/Advanced`} />
    </Tabs>
  );
};
