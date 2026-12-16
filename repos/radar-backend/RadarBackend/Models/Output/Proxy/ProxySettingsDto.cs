namespace RadarBackend.Models.Output.Proxy
{
    public class ProxySettingsDto : Dto<int>
    {
        public string ProxyHost { get; set; }
        public int ProxyPort { get; set; }
        public IEnumerable<string> NoProxy { get; set; }

        public override int Identity() => 1;

        public static ProxySettingsDto Create(string proxy_host, int proxy_port, IEnumerable<string> no_proxy) =>
            new ProxySettingsDto
            {
                ProxyHost = proxy_host,
                ProxyPort = proxy_port,
                NoProxy = no_proxy,
            };
    }
}
