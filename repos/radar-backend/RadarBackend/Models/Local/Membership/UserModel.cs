using RadarBackend.Libraries;
using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class UserModel
    {
        public string username { get; set; }
        public string email { get; set; }
        public string wwid { get; set; }
        public string costCenter { get; set; }
        public string businessGroup { get; set; }
        public string businessUnit { get; set; }

        //Constructor with username, email and WWID
        public UserModel(string username, string email, string wwid, string costCenter, string businessGroup, string businessUnit)
        {
            this.username = username;
            this.email = email;
            this.wwid = wwid;
            this.costCenter = costCenter;
            this.businessGroup = businessGroup;
            this.businessUnit = businessUnit;
        }

        //Constructor with searchResponse and property mappings for LDAP
        public UserModel(ISearchResponseWrapper searchResponse, List<LdappropertiesMapping> propertiesMappings)
        {
            foreach (var property in propertiesMappings)
            {
                string value = searchResponse.GetPropertyValue(property.Property);
                var propertyInfo = GetType().GetProperty(property.Name);
                if (propertyInfo != null)
                {
                    propertyInfo.SetValue(this, value, null);
                }
            }
        }
    }
}
