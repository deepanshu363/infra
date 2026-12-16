using System.Web;

namespace RadarBackend.Models.Local.Jenkins
{
    public class Parameter
    {
        public string key;
        private object val;
        public bool encode;

        public Parameter(string key, object val, bool encode = false)
        {
            this.key = key;
            this.val = val;
            this.encode = encode;
        }

        public string GetValue()
        {
            if (val != null)
            {
                if (encode)
                {
                    return HttpUtility.UrlEncode(val.ToString());
                }
                return val.ToString();
            }
            return string.Empty;
        }
    }
}
