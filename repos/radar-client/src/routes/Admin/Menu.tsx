import { FaCogs, FaKey, FaServer, FaDocker } from 'react-icons/fa';
import { MdMonitorHeart, MdDomain, MdGroup } from 'react-icons/md';
import { PiSignature } from 'react-icons/pi';
import { Tab } from '../Utility/Tab';
import { Tabs } from '../Utility/Tabs';

export const Menu = () => (
  <Tabs>
    <Tab icon={<MdGroup />} target="/Users" />
    <Tab icon={<FaKey />} target="/Permissions" />
    <Tab icon={<MdDomain />} target="/Products" />
    <Tab icon={<FaServer />} target="/Servers" />
    <Tab icon={<FaCogs />} target="/Configuration" />
    <Tab icon={<FaDocker />} target="/Docker" />
    <Tab icon={<PiSignature />} target="/Signing" />
    <Tab icon={<MdMonitorHeart />} target="/Links" />
  </Tabs>
);
