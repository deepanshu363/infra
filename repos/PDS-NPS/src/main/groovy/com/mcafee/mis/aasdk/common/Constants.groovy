package com.mcafee.mis.aasdk.common

import org.apache.commons.lang.StringUtils

@SuppressWarnings(["GrUnnecessarySemicolon","GroovyUnusedDeclaration"])
class Constants {
    public static ArrayList<String> podPrefixDenyList = ["CDA", "PDS", "LVS", "EDE"]
    public static String Stuff = "bWlzYXV0bw=="
    public static String Things = "bWlzYXV0bw=="
    public static String ThatDomain = "YmVhcWEubGFi"
    public static String InfrastructureDomain = "BEAENG.MFEENG.ORG"
    public static String CDAonCDADomain = "cda.bea.lab"
    public static String EdeDomain = "ede.bea.lab"
    public static String corpzoneDomain = "corpzone.internalzone.com"
    public static String entsecDomain = "corp.entsec.com"
    public static String corpNaiDomain = "corp.nai.org"
    public static String ProdCacheFQDN = "10.17.178.32"
    public static String ProdCacheFQDNIPv6 = "2607-8d40-42-3667--21.ipv6-literal.net"
    public static String StageCacheFQDN = "10.17.176.32"
    public static String Stage3CacheFQDN = "10.17.178.32"
    public static String StageCacheFQDNIPv6 = ""
    public static String Stage3CacheFQDNIPv6 = ""
    public static String ProdCacheHostname = "CDACacheProd"
    public static String StageCacheHostname = "CDACacheStage"

    public static String FallbackDomain = "cda.bea.lab"
    public static String FallbackNoProxy = "127.0.0.1,localhost,*.local,10.62.88.*,10.62.89.*,10.62.90.*,10.62.91.*,10.62.92.*,10.62.93.*,10.62.94.*,10.62.95.*,10.25.*.*,10.26.*.*,10.27.*.*,10.140.*.*,10.45.188.*,10.56.11*.*,10.57.*.*,10.213.24*.*,rollout.qiblade.corpzone.internalzone.com,*-vc*.beaeng.mfeeng.org,cda*.beaeng.mfeeng.org,lvs*.beaeng.mfeeng.org,lv2*.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal,.local"

    public static String ProdBStarFQDN = "CDABSTARPROD1.${InfrastructureDomain}"
    public static String StageBStarFQDN = "CDABSTARSTAGE1.${InfrastructureDomain}"
    public static Long DefaultClientIOPs = 2000L
    public static Long DefaultServerIOPs = 2000L
    public static Long MaximumAllowedIOPs = 3000L
    public static IOPS_SET_POINT DefaultIOPsPoint = IOPS_SET_POINT.CLONE
    public static LogDateFormat = "yyyy.MM.dd-HH:mm:ss.SSS"
    public static LogFileNameDateFormat = "yyyyMMdd-HHmmss"
    public static OrbitNodeDateFormat = "yyyyMMdd"
    public static LogFileNameTimeFormatShort = "HHmmss"
    public static String LoadBalancerIP = "10.84.96.254"
    public static Integer JMAInstancesPerVM = 5
    public static Integer JMAsPerEnvironment = 5
    public static Integer REAPERsPerEnvironment = 1
    public static Integer JMAsPerCDAonCDAEnvironment = 1
    public static Integer REAPERsPerCDAonCDAEnvironment = 1
    public static String PRODJMSHostName = "CDAAPPPROD001"
    public static String STAGEJMSHostName = "CDAAPPSTAGE001"
    public static String CDAJMSHostName = "CDAJMSV2"
    public static String PRODJMAHostName = "CDAJMAPROD"
    public static String STAGEJMAHostName = "CDAJMASTAGE"
    public static String CDAJMAHostName = "CDAJMAV2"
    public static String PRODREAPERHostName = "CDARPRPROD"
    public static String STAGEREAPERHostName = "CDARPRSTAGE"
    public static String CDAREAPERHostName = "CDAREAPERV2"
    public static String SuseActivationCode = "CE903819A6BBC42A"
    // Replace it with a generic mail id in future
    public static String SuseRegisteredMail = "_28619b@trellix.com"

    // No more Radar Id File... we'll eventually get the ID in a ResolvedBAS.
    public static String RadarIdFile = "Radar_Build_Record.log"
    static String AWS_STATE_MONITOR_FILE = "AWS_State_Change_Monitor.json"

    public static final String DefaultAppClassRoot = "com.mcafee.mis.aasdk.app"

    static Integer secondsToMilliseonds(Integer seconds) {
        return seconds * 1000
    }

    static Integer secondsToMilliseonds(long seconds) {
        return seconds * 1000
    }

    static Integer minutesToMilliseconds(Integer minutes) {
        return secondsToMilliseonds(minutes * 60)
    }

    static Integer minutesToSeconds(Integer minutes) {
        return minutes * 60
    }

    static Integer millisecondsToSeconds(Integer millis) {
        return (millis / 1000)
    }

    static Integer millisecondsToSeconds(long millis) {
        return (millis / 1000)
    }

    static Integer millisecondsToMinutes(long millis) {
        return (millis / 60000)
    }

    static enum OSEDITION {
        // Servers
        STANDARD('STANDARD', 'std', 'Standard Edition'),
        DATACENTER('DATACENTER', 'data', 'Datacenter Edition'),
        WORKGROUP('WORKGROUP', 'work','Workgroup Edition'),
        ESSENTIALS('ESSENTIALS', 'ess','Essentials Edition'),
        // Workstation
        PROFESSIONAL('PROFESSIONAL', 'pro','Professional Edition'),
        ENTERPRISE('ENTERPRISE', 'ent','Enterprise Edition'),
        ULTIMATE('ULTIMATE', 'ult','Ultimate Edition'),
        HOME('HOME', 'home','Home Edition'),
        // Win 7
        HOMEBASIC('HOMEBASIC', 'hbas','Home Basic Edition'),
        HOMEPREMIUM('HOMEPREMIUM', 'hpre','Home Premium Edition'),
        UNKNOWN('UNKNOWN', '','Unknown Edition')

        final String id;
        final String shortName;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osEdit ->
                map.put(osEdit.id, osEdit)
            }
        }

        private OSEDITION(String id, String shortName, String desc) {
            this.id = id;
            this.shortName = shortName;
            this.desc = desc;
        }

        static OSEDITION getOSEditionEnum(String id) {
            if(!StringUtils.isEmpty(id) && null != map[id.toUpperCase()]) {
                return (OSEDITION)map[id.toUpperCase()]
            }
            return UNKNOWN
        }

        static OSEDITION getOSEditionFromShortName(String shrtNam) {
            OSEDITION toRet = UNKNOWN
            map.values().each { oneVal ->
                if(shrtNam == oneVal.shortName.toString()) {
                    toRet = (OSEDITION)oneVal
                }
            }
            return toRet
        }
    }

    static enum OSLANGUAGE {
        GERMAN('GERMAN', 'de-DE', 'German Language'),
        FRENCH('FRENCH', 'fr-FR', 'French Language'),
        ENGLISH('ENGLISH', 'en-US', 'English Language'),
        JAPANESE('JAPANESE', 'ja-JP', 'Japanese Language'),
        SPANISH('SPANISH', 'es-ES', 'Spanish Language'),
        RUSSIAN('RUSSIAN', 'ru-RU', 'Russian Language'),
        KOREAN('KOREAN', 'ko-KR', 'Korean Language'),
        TURKISH('TURKISH', 'tr-TR', 'Turkish Language'),
        PORTUGUESE('PORTUGUESE', 'pt-PT', 'Portuguese Language'),
        DANISH('DANISH', 'da-DK', 'Danish Language'),
        CZECH('CZECH', 'cs-CZ', 'Czech Language'),
        DUTCH('DUTCH', 'nl-NL', 'Dutch Language'),
        FINNISH('FINNISH', 'fi-FI', 'Finnish Language'),
        NORWEGIAN('NORWEGIAN', 'no-NB', 'Norwegian Language'),
        POLISH('POLISH', 'pl-PL', 'Polish Language'),
        SWEDISH('SWEDISH', 'sv-SE', 'Swedish Language'),
        ITALIAN('ITALIAN', 'it-IT', 'Italian Language'),
        SIMPLIFIED_CHINESE('SIMPLIFIED_CHINESE', 'zh-CN', 'Simplified Chinese Language'),
        TRADITIONAL_CHINESE('TRADITIONAL_CHINESE', 'zh-TW', 'Traditional Chinese Language'),
        BRAZILIAN_PORTUGUESE('BRAZILIAN_PORTUGUESE', 'pt-BR', 'Brazilian Portuguese Language'),
        ARABIC_UAE('ARABIC_UAE', 'ar-AE', 'Arabic Language'),
        HEBREW('HEBREW', 'he-IL', 'Hebrew Language'),
        GREEK('GREEK', 'el-GR', 'Greece Language'),
        SERBIAN_LATIN('SERBIAN_LATIN', 'sr-Latn-CS', 'Serbian Language'),
        TESTLANG('TESTLANG', 'xx-XX', 'Test Language'),
        UNKNOWN('UNKNOWN', 'yy-yy', 'Unknown')

        final String id;
        final String lang;
        final String desc;

        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osType ->
                map.put(osType.id, osType)
            }
        }

        private OSLANGUAGE(String id, String lang, String desc) {
            this.id = id;
            this.lang = lang;
            this.desc = desc;

        }

        static OSLANGUAGE getOSLanguageEnum(String id) {
            if(null != map[id.toUpperCase()]) {
                return (OSLANGUAGE)map[id.toUpperCase()]
            }
            return UNKNOWN
        }

        static OSLANGUAGE getOSLanguageFromLangId(String langId) {
            OSLANGUAGE toRet = null
            map.values().each { oneVal ->
                if(langId == oneVal.lang.toString()) {
                    toRet = (OSLANGUAGE)oneVal
                }
            }
            return toRet
        }
    }

    static enum Localization {
        GERMAN('GERMAN', 'de-DE', 'Latin1_General_CI_AS', '1031', '1', 'German', 'German Language'),
        FRENCH('FRENCH', 'fr-FR', 'French_CI_AS', '1036', '2', 'French', 'French Language'),
        ENGLISH('ENGLISH', 'en-US', 'SQL_Latin1_General_CP1_CI_AS', '1033', '0', 'English', 'English Language'),
        JAPANESE('JAPANESE', 'ja-JP', 'Japanese_CI_AS', '1041', '3', 'Japanese', 'Japanese Language'),
        SPANISH('SPANISH', 'es-ES', 'Modern_Spanish_CI_AS', '3082', '5', 'Spanish', 'Spanish Language'),
        RUSSIAN('RUSSIAN', 'ru-RU', 'Cyrillic_General_CI_AS', '1049', '21', 'Russian', 'Russian Language'),
        KOREAN('KOREAN', 'ko-KR', 'Korean_Wansung_CI_AS', '1042', '29', 'Korean', 'Korean Language'),
        TURKISH('TURKISH', 'tr-TR', 'Turkish_CI_AS', '1055', '22', 'Turkish', 'Turkish Language'),
        PORTUGUESE('PORTUGUESE', 'pt-PT', 'Latin1_General_CI_AS', '2070', '9', 'Portuguese', 'Portuguese Language'),
        DANISH('DANISH', 'da-DK', 'Danish_Norwegian_CI_AS', '1030', '4', 'Danish', 'Danish Language'),
        CZECH('CZECH', 'cs-CZ', 'Czech_CI_AS', '1029', '12', 'Czech', 'Czech Language'),
        DUTCH('DUTCH', 'nl-NL', 'Latin1_General_CI_AS', '1043', '7', 'Dutch', 'Dutch Language'),
        FINNISH('FINNISH', 'fi-FI', 'Finnish_Swedish_CI_AS', '1035', '10', 'Finnish', 'Finnish Language'),
        NORWEGIAN('NORWEGIAN', 'no-NB', 'Danish_Norwegian_CI_AS', '2068', '8', 'Norwegian', 'Norwegian Language'),
        POLISH('POLISH', 'pl-PL', 'Polish_CI_AS', '1045', '14', 'Polish', 'Polish Language'),
        SWEDISH('SWEDISH', 'sv-SE', 'Finnish_Swedish_CI_AS', '1053', '11', 'Swedish', 'Swedish Language'),
        ITALIAN('ITALIAN', 'it-IT', 'Latin1_General_CI_AS', '1040', '6', 'Italian', 'Italian Language'),
        SIMPLIFIED_CHINESE('SIMPLIFIED_CHINESE', 'zh-CN', 'Chinese_PRC_CI_AS', '2052', '30', 'Simplified Chinese', 'Simplified Chinese Language'),
        TRADITIONAL_CHINESE('TRADITIONAL_CHINESE', 'zh-TW', 'Chinese_Taiwan_Stroke_CI_AS', '1028', '28', 'Traditional Chinese', 'Traditional Chinese Language'),
        BRAZILIAN_PORTUGUESE('BRAZILIAN_PORTUGUESE', 'pt-BR', 'Latin1_General_CI_AS', '1046', '27', 'Brazilian', 'Brazilian Portuguese Language'),
        ARABIC_UAE('ARABIC_UAE', 'ar-AE', 'Arabic_CI_AS', '14337', '31', 'Arabic', 'Arabic Language'),
        HEBREW('HEBREW', 'he-IL', 'Hebrew_CI_AS', '1037', 'unknown', 'unknown', 'Hebrew Language'),
        GREEK('GREEK', 'el-GR', 'Greek_CI_AS', '1032', '19', 'Greek', 'Greece Language'),
        SERBIAN_LATIN('SERBIAN_LATIN', 'sr-Latn-CS', 'Latin1_General_CI_AI', '2074', 'unknown', 'unknown', 'Serbian Language'),
        TESTLANG('TESTLANG', 'xx-XX', 'SQL_Latin1_General_CP1_CI_AS', '1033', '0', 'English', 'Test Language'),
        UNKNOWN('UNKNOWN', 'yy-yy', '', '', '', 'unknown', 'Unknown')

        final String id;
        final String lang;
        final String sqlCollation;
        final String lcid;
        final String langId;
        final String sqlLanguageName;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osType ->
                map.put(osType.id, osType)
            }
        }

        private Localization(String id, String lang, String sqlCollation, String lcid, String langId, String sqlLanguageName, String desc) {
            this.id = id;
            this.lang = lang;
            this.desc = desc;

            // Collation:               https://docs.microsoft.com/en-us/sql/relational-databases/collations/collation-and-unicode-support?view=sql-server-ver15
            // LCID:                    https://docs.microsoft.com/en-us/openspecs/office_standards/ms-oe376/6c085406-a698-4e12-9d4d-c3b0ee3dbc4a
            // LangID:                  https://database.guide/list-of-all-languages-and-associated-date-formats-in-sql-server-2017/
            // SQL Language Name:       https://database.guide/how-to-get-a-list-of-all-languages-in-sql-server-t-sql/
            this.sqlCollation = sqlCollation;
            this.lcid = lcid;
            this.langId = langId;
            this.sqlLanguageName = sqlLanguageName;
        }

        static Localization getLocalizationEnum(String id) {
            if(null != map[id.toUpperCase()]) {
                return (Localization)map[id.toUpperCase()]
            }
            return UNKNOWN
        }

        static Localization getLocalizationFromSqlLanguageName(String sqlLanguageName) {
            Localization toRet = null
            map.values().each { oneVal ->
                if(sqlLanguageName == oneVal.sqlLanguageName.toString()) {
                    toRet = (Localization)oneVal
                }
            }
            return toRet
        }
    }


    static enum OSLANGUAGE_KEYWORDS {
        //lang, policyType, Group Name, Description
        GERMAN('GERMAN', ["POLICYTYPE": 'Allgemein', "GROUPNAME": 'Eigene Organisation', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!!-Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!!-Anwendungs-Server' ,"Description": 'German Language']),
        ENGLISH('ENGLISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'English Language']),
        FRENCH('FRENCH', ["USERS": 'Utilisateurs',"ADMINISTRATOR": 'Administrateur',"POLICYTYPE": 'G\u00e9n\u00e9ral', "GROUPNAME": 'Mon organisation',"EPOSERVER": 'Serveur McAfee ePolicy Orchestrator !!version!!', "EPOAPPLICATION" : 'Serveur d\'applications McAfee ePolicy Orchestrator !!version!!', "Description": 'French Language']),
        JAPANESE('JAPANESE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": '\u5168\u822C', "GROUPNAME": "", "Description": 'Japanese Language']),
        RUSSIAN('RUSSIAN', ["USERS": 'Users',"ADMINISTRATOR": '\u0410\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440',"POLICYTYPE": 'General', "GROUPNAME": "", "Description": 'Russian Language']),
        //#TODO  \u30E6\u30FC\u30B6\u30FC\u306E\u7D44\u7E54 groupname does not work for Japanese , probably a bug in epo, followup
        SPANISH('SPANISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrador',"POLICYTYPE": 'General', "GROUPNAME": 'Mi', "EPOSERVER": "Servidor de McAfee ePolicy Orchestrator !!version!!", "EPOAPPLICATION" : 'Servidor de aplicaciones de McAfee ePolicy Orchestrator !!version!!', "Description": 'Spanish Language']),
        SIMPLIFIED_CHINESE('SIMPLIFIED_CHINESE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Simplified Chinese Language']),
        TRADITIONAL_CHINESE('TRADITIONAL_CHINESE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Traditional Chinese Language']),
        KOREAN('KOREAN', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Korean Language']),
        PORTUGUESE('PORTUGUESE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrador',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Portuguese Language']),
        DANISH('DANISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Danish Language']),
        CZECH('CZECH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Czech Language']),
        DUTCH('DUTCH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Dutch Language']),
        FINNISH('FINNISH', ["USERS": 'Users',"ADMINISTRATOR": '\u004a\u00e4\u0072\u006a\u0065\u0073\u0074\u0065\u006c\u006d\u00e4\u006e\u0076\u0061\u006c\u0076\u006f\u006a\u0061',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Finnish Language']),
        NORWEGIAN('NORWEGIAN', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Norwegian Language']),
        POLISH('POLISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Polish Language']),
        SWEDISH('SWEDISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrat\u00f6r',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Swedish Language']),
        TURKISH('TURKISH', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Turkish Language']),
        ITALIAN('ITALIAN', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Italian Language']),
        BRAZILIAN_PORTUGUESE('BRAZILIAN_PORTUGUESE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrador',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Brazilian Portuguese Language']),
        ARABIC_UAE('ARABIC_UAE', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Arabic Language']),
        HEBREW('HEBREW', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Hebrew Language']),
        GREEK('GREEK', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Greek Language']),
        SERBIAN_LATIN('SERBIAN_LATIN', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'Serbian Language']),
        TESTLANG('TESTLANG', ["USERS": 'Users',"ADMINISTRATOR": 'Administrator',"POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "EPOSERVER": "McAfee ePolicy Orchestrator !!version!! Server", "EPOAPPLICATION" : 'McAfee ePolicy Orchestrator !!version!! Application Server', "Description": 'English Language']),
        UNKNOWN('UNKNOWN', ["POLICYTYPE": 'General', "GROUPNAME": 'My Organization', "Description": 'Unknown'])






        final String key;
        final ArrayList<Map<String, String>> osKeyWords = new ArrayList<Map<String, String>>();
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each {
                map.put(it.key, it.osKeyWords)
            }
        }

        private OSLANGUAGE_KEYWORDS(String id, Map<String, String> values) {
            this.key = id;
            osKeyWords.add(values)
        }

        static String getValueFromOSLanguageKeyWords(OSLANGUAGE id, String key) {

            boolean found = false

            if(id != null && id != OSLANGUAGE.UNKNOWN && !StringUtils.isEmpty(key)) {
                map[id.getId().toUpperCase()][0].each {
                    if(it.toString().toUpperCase().contains(key.toUpperCase())) {
                        found = true
                    }
                }
            } else {
                return null
            }

            if(found) {
                return getOSLanguageKeyWords(id, key)
            } else {
                return getOSLanguageKeyWords(OSLANGUAGE.ENGLISH, key)
            }

        }

        // FIXME: jdaiker thinks this should be private?
        static String getOSLanguageKeyWords(OSLANGUAGE lang, String key) {
            if(lang !=null && lang != OSLANGUAGE.UNKNOWN  && !StringUtils.isEmpty(key)) {
                return map[lang.getId().toUpperCase()][0][key.toUpperCase()]
            }else{
                return null
            }
        }
    }

    static enum OSLANGUAGE_EXTENSIONINFO {
        //lang, policyType, Group Name, Description
        GERMAN('GERMAN', ["Description": 'German Language']),
        ENGLISH('ENGLISH', ["POLICYTYPE": 'agent.general.title', "POLICYEXTENSIONNAME": 'EPOAGENTMETA', "GROUPNAME": "my.organization", "GROUPEXTENSIONNAME": 'ComputerMgmt', "Description": 'English Language']),
        FRENCH('FRENCH', ["Description": 'French Language']),
        JAPANESE('JAPANESE', ["Description": 'Japanese Language']),
        SPANISH('SPANISH', ["Description": 'Spanish Language']),
        KOREAN('KOREAN', ["Description": 'Korean Language']),
        PORTUGUESE('PORTUGUESE', ["Description": 'Portuguese Language']),
        DANISH('DANISH', ["Description": 'Danish Language']),
        CZECH('CZECH', ["Description": 'Czech Language']),
        DUTCH('DUTCH', ["Description": 'Dutch Language']),
        FINNISH('FINNISH', ["Description": 'Finnish Language']),
        NORWEGIAN('NORWEGIAN', ["Description": 'Norwegian Language']),
        POLISH('POLISH', ["Description": 'Polish Language']),
        SWEDISH('SWEDISH', ["Description": 'Swedish Language']),
        TURKISH('TURKISH', ["Description": 'Turkish Language']),
        RUSSIAN('RUSSIAN', ["Description": 'Russian Language']),
        ITALIAN('ITALIAN', ["Description": 'Italian Language']),
        ARABIC_UAE('ARABIC_UAE', ["Description": 'Arabic Language']),
        HEBREW('HEBREW', ["Description": 'Hebrew Language']),
        GREEK('GREEK', ["Description": 'Greek Language']),
        SERBIAN_LATIN('SERBIAN_LATIN', ["Description": 'Serbian Language']),
        SIMPLIFIED_CHINESE('SIMPLIFIED_CHINESE', ["Description": 'Simplified Chinese Language']),
        TRADITIONAL_CHINESE('TRADITIONAL_CHINESE', ["Description": 'Traditional Chinese Language']),
        BRAZILIAN_PORTUGUESE('BRAZILIAN_PORTUGUESE', ["Description": 'Brazilian Portuguese Language']),
        UNKNOWN('UNKNOWN', ["Description": 'Unknown'])

        final String key;
        final ArrayList<Map<String, String>> osExtInfo = new ArrayList<Map<String, String>>();
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each {
                map.put(it.key, it.osExtInfo)
            }
        }

        private OSLANGUAGE_EXTENSIONINFO(String id, Map<String, String> values) {
            this.key = id;
            osExtInfo.add(values)
        }

        //Grabbing localized if it exists, ENGLISH otherwise...
        static String getValueFromOSExtInfo(OSLANGUAGE id, String key) {

            boolean found = false

            if(id != null && id != OSLANGUAGE.UNKNOWN && !StringUtils.isEmpty(key)) {
                map[id.getId().toUpperCase()][0].each {
                    if(it.toString().toUpperCase().contains(key.toUpperCase())) {
                        found = true
                    }
                }
            } else {
                return null
            }

            if(found) {
                return getOSExtInfo(id, key)
            } else {
                return getOSExtInfo(OSLANGUAGE.ENGLISH, key)
            }

        }

        static String getOSExtInfo(OSLANGUAGE lang, String key) {
            if(lang != null && lang != OSLANGUAGE.UNKNOWN && !StringUtils.isEmpty(key)) {
                return map[lang.getId().toUpperCase()][0][key.toUpperCase()]
            } else {
                return null
            }
        }
    }
    static enum OSTYPE {
        WINDOWS('WINDOWS', 'Microsoft Windows'),
        MAC('MAC', 'Apple Mac OS'),
        LINUX('LINUX', 'Linux'),
        UNKNOWN('UNKNOWN', 'Unknown')

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osType ->
                map.put(osType.id, osType)
            }
        }

        private OSTYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static OSTYPE getOSTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum BITNESS {
        X32('32', '32 bit'),
        X64('64', '64 bit'),
        BOTH('BOTH', 'both'),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ bitness ->
                map.put(bitness.id, bitness)
            }
        }

        private BITNESS(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static BITNESS getBitnessEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum IPSTACK {
        IPv4('ipv4', 'IPv4'),
        IPv6('ipv6', 'IPv6'),
        DUAL_STACK('dual stack', 'Dual Stack'),
        UNKNOWN('UNKNOWN', 'Unknown')

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osType ->
                map.put(osType.id, osType)
            }
        }

        private IPSTACK(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static IPSTACK getOSTypeEnum(String id) {
            IPSTACK RES = map[id]
            if(RES != null){
                return RES
            }

            if(id.equalsIgnoreCase("ipv4")){
                return IPSTACK.IPv4
            } else if (id.equalsIgnoreCase("ipv6")) {
                return IPSTACK.IPv6
            } else if (id.equalsIgnoreCase("dual stack")) {
                return IPSTACK.DUAL_STACK
            }
            return null
        }
    }

    static enum NETWORK_TYPE {
        CDA_IPv4('cda_ipv4', 'CDA IPv4'),
        CDA_IPv6('cda_ipv6', 'CDA IPv6'),
        CDA_DUAL('cda_dual', 'CDA Dual Stack'),
        RED_INFRA('red_infra', 'CDA Red Infrastructure'),
        ORBIT_IPv4('orbit_ipv4', 'ORBIT IPv4'),
        AWS('aws', 'AWS'),
        GCP('gcp', 'GCP'),
        CDA_GCP_IPv4('cda_gcp_ipv4', 'CDA GCP IPv4'),
        CDA_GCP_DUAL('cda_gcp_dual', 'CDA GCP Dual'),
        CDA_GCP_IPv6('cda_gcp_ipv6', 'CDA GCP IPv6'),
        ORBIT_GCP('orbit_gcp', 'ORBIT GCP'),
        UNKNOWN('UNKNOWN', 'Unknown')

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osType ->
                map.put(osType.id, osType)
            }
        }

        private NETWORK_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static NETWORK_TYPE getOSTypeEnum(String id) {
            NETWORK_TYPE RES = map[id]
            if(RES != null){
                return RES
            }

            if(id.equalsIgnoreCase("cda_ipv4")){
                return CDA_IPv4
            } else if (id.equalsIgnoreCase("cda_ipv6")) {
                return CDA_IPv6
            } else if (id.equalsIgnoreCase("cda_dual")) {
                return CDA_DUAL
            } else if (id.equalsIgnoreCase("orbit_ipv4")) {
                return ORBIT_IPv4
            }
            return null
        }
    }
    static enum SERVICE_STATUS {
        RUNNING('RUNNING', 'RUNNING', '', ''),
        STOPPED('STOPPED', 'STOPPED', '', ''),
        STOPPING('STOPPING', 'STOP_PENDING', '', ''),
        STARTING('STARTING', 'START_PENDING', '', ''),
        PAUSED('PAUSED', 'PAUSED', '', ''),
        PAUSING('PAUSING', 'PAUSE_PENDING', '', ''),
        CONTINUING('CONTINUING', 'CONTINUE_PENDING', '', ''),
        UNKOWN('UNKOWN', null, null, null),

        final String id;
        final String windows;
        final String linux;
        final String mac;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ type ->
                map.put(type.id, type)
            }
        }

        private SERVICE_STATUS(String id, String windows, String linux, String mac) {
            this.id = id;
            this.windows = windows;
            this.linux = linux;
            this.mac = mac;
        }

        static SERVICE_STATUS getTypeEnum(String message, OSTYPE osType) {
            for (SERVICE_STATUS oneStatus : values()) {
                String currentValue
                String parsedMessage = message
                switch(osType) {
                    case OSTYPE.WINDOWS:
                        currentValue = oneStatus.windows
                        break
                    case OSTYPE.LINUX:
                        currentValue = oneStatus.linux
                        break
                    case OSTYPE.MAC:
                        currentValue = oneStatus.mac
                        break
                    case OSTYPE.UNKNOWN:
                        currentValue = oneStatus.windows
                        break
                }

                if (currentValue != null && parsedMessage.contains(currentValue)) {
                    return oneStatus
                }
            }
            return UNKOWN
        }
    }

    // https://www.gaijin.at/en/lstwinver.php
    // https://prajwaldesai.com/windows-operating-system-version-numbers/
    // https://en.wikipedia.org/wiki/List_of_Microsoft_Windows_versions
    static enum OSVERSION {
        WINXP('WINXP', 'Windows XP', OSTYPE.WINDOWS, 0, null, []),
        WIN2K3('WIN2K3', 'Windows Server 2003', OSTYPE.WINDOWS, 3, null, []),
        WIN2K8('WIN2K8', 'Windows Server 2008', OSTYPE.WINDOWS, 0, null, []),
        WIN7('WIN7', 'Windows 7', OSTYPE.WINDOWS, 6,'ver', ['6.2.760']),
        WIN2K8R2('WIN2K8R2', 'Windows 2008 R2', OSTYPE.WINDOWS, 3, null, []),
        WIN2K8R2CORE('WIN2K8R2CORE', 'Windows 2008 R2', OSTYPE.WINDOWS, 4, 'ver', ['6.1.7601']),
        WIN8('WIN8', 'Windows 8', OSTYPE.WINDOWS,9, null, []),
        WIN81('WIN81', 'Windows 8.1', OSTYPE.WINDOWS, 12, 'systeminfo', ['windows 8.1']),
        WIN2K12('WIN2K12', 'Windows Server 2012', OSTYPE.WINDOWS, 6, null, []),
        WIN2K12R2('WIN2K12R2', 'Windows Server 2012 R2', OSTYPE.WINDOWS, 9,'systeminfo', ['server 2012 r2']),
        WIN2K12R2CORE('WIN2K12R2CORE', 'Windows Server 2012 R2', OSTYPE.WINDOWS, 10,'ver', ['6.3.9600']),
        WIN10('WIN10', 'Windows 10 Threshold 1 (1507)', OSTYPE.WINDOWS, 15, 'ver', ['10.0.10240']),
        WIN101('WIN101', 'Windows 10.1 (1511)', OSTYPE.WINDOWS, 18,'ver', ['10.0.10586']),
        WIN10RS('WIN10RS', 'Windows 10 Redstone (1607)', OSTYPE.WINDOWS, 21,'ver', ['10.0.14393']),
        WIN10RS2('WIN10RS2', 'Windows 10 Redstone 2 (1703)', OSTYPE.WINDOWS,24, 'ver', ['10.0.15063']),
        WIN10RS3('WIN10RS3', 'Windows 10 Redstone 3 (1709)', OSTYPE.WINDOWS, 27,'ver', ['10.0.16299']),
        WIN10RS4('WIN10RS4', 'Windows 10 Redstone 4 (1803)', OSTYPE.WINDOWS,30, 'ver', ['10.0.17134']),
        WIN10RS5('WIN10RS5', 'Windows 10 Redstone 5 (1809)', OSTYPE.WINDOWS,33, 'ver', ['10.0.17763']),
        WIN1019H1('WIN1019H1', 'Windows 10 2019 First Half (1903)', OSTYPE.WINDOWS,36, 'ver', ['10.0.18362']),
        WIN1019H2('WIN1019H2', 'Windows 10 2019 Second Half (1909)', OSTYPE.WINDOWS,39, 'ver', ['10.0.18363']),
        WIN1020H1('WIN1020H1', 'Windows 10 2020 First Half (2004)', OSTYPE.WINDOWS,42, 'ver', ['10.0.19041']),
        WIN1020H2('WIN1020H2', 'Windows 10 2020 Second Half (20150)', OSTYPE.WINDOWS,115, 'ver', ['10.0.20150.1000']),
        WIN1021H1('WIN1021H1', 'Windows 10 2021 First Half (2104)', OSTYPE.WINDOWS,135, 'ver', ['10.0.19041']),
        WINVD20H2('WINVD20H2', 'Windows Virtual Desktop', OSTYPE.WINDOWS,129, 'ver', ['10.0.20150.1000']),
        WIN10SA('WIN10SA', 'Microsoft Windows 10 Enterprise multi-session', OSTYPE.WINDOWS,115, 'ver', ['10.0.20150.1000']),
        WIN10IP('WIN10IP', 'Microsoft Windows 10 Enterprise Internal Preview', OSTYPE.WINDOWS,162, 'ver', ['10.0.20150.1000']),
        WINVDSA('WINVDSA', 'Microsoft Windows 10 Enterprise multi-session', OSTYPE.WINDOWS,159, 'ver', ['10.0.20150.1000']),
        WINVDIP('WINVDIP', 'Microsoft Windows 10 Enterprise multi-session Internal Preview', OSTYPE.WINDOWS,129, 'ver', ['10.0.20150.1000']),
        WIN2K16('WIN2K16', 'Windows Server 2016', OSTYPE.WINDOWS, 12,'systeminfo', ['server 2016']),
        WIN2K16CORE('WIN2K16CORE', 'Windows Server 2016', OSTYPE.WINDOWS, 13,'ver', ['10.0.14393']),
        WIN2K19('WIN2K19', 'Windows Server 2019', OSTYPE.WINDOWS, 34,'systeminfo', ['server 2019']),
        WIN2K19CORE('WIN2K19CORE', 'Windows Server 2019 Standard', OSTYPE.WINDOWS, 35,'ver', ['10.0.17763']),
        WIN2K22('WIN2K22', 'Windows Server 2022', OSTYPE.WINDOWS, 179,'systeminfo', ['server 2022']),
        WIN2K22CORE('WIN2K22CORE', 'Windows Server 2022 Standard', OSTYPE.WINDOWS, 180,'systeminfo', ['server 2022']),
        WINSRV1809('WINSRV1809', 'Windows Server 1809', OSTYPE.WINDOWS,106, 'ver', ['10.0.17763.1']),
        WINSRV1903('WINSRV1903', 'Windows Server 1903', OSTYPE.WINDOWS,109, 'ver', ['10.0.18362.30']),
        WINSRV1909('WINSRV1909', 'Windows Server 1909', OSTYPE.WINDOWS,112, 'ver', ['10.0.18363.418']),
        WINSRV2004('WINSRV2004', 'Windows Server 2004', OSTYPE.WINDOWS,113, 'ver', ['10.0.19041']),
        WINSRV20H2('WINSRV20H2', 'Windows Server 20150', OSTYPE.WINDOWS,114, 'ver', ['10.0.20150.1000']),
        WINSRVC20H2('WINSRVC20H2', 'Windows Server 20150', OSTYPE.WINDOWS,129, 'ver', ['10.0.20150.1000']),
        WINSRVC21H1('WINSRVC21H1', 'Windows Server 20150', OSTYPE.WINDOWS,156, 'ver', ['10.0.20150.1000']),
        WINSRVCSA('WINSRVCSA', 'Windows Server 20150', OSTYPE.WINDOWS,129, 'ver', ['10.0.20150.1000']),
        CENTOS('CENTOS', 'CentOS', OSTYPE.LINUX,  36, 'cat /etc/system-release', ['CentOS']),
        CENTOS6X('CENTOS6X', 'CentOS 6.x', OSTYPE.LINUX,  39, 'cat /etc/centos-release', ['CentOS release 6']),
        CENTOS7X('CENTOS7X', 'CentOS 7.x', OSTYPE.LINUX,  42, 'cat /etc/centos-release', ['CentOS release 7']),
        CENTOS8X('CENTOS8X', 'CentOS 8.x', OSTYPE.LINUX,  45, 'cat /etc/centos-release', ['CentOS release 8']),
        REDHAT('REDHAT', 'RedHat', OSTYPE.LINUX,  46, 'cat /etc/system-release', ['Red Hat']),
        REDHAT6X('REDHAT6X', 'RedHat 6.x', OSTYPE.LINUX,  47, 'cat /etc/redhat-release', ['Red Hat Enterprise Linux Server release 6']),
        REDHAT7X('REDHAT7X', 'RedHat 7.x', OSTYPE.LINUX,  48, 'cat /etc/redhat-release', ['Red Hat Enterprise Linux Server release 7']),
        REDHAT8X('REDHAT8X', 'RedHat 8.x', OSTYPE.LINUX,  49, 'cat /etc/redhat-release', ['Red Hat Enterprise Linux Server release 8']),
        DEBIAN('DEBIAN', 'Debian', OSTYPE.LINUX, 48, null, []),
        DEBIAN9X('DEBIAN9X', 'Debian GNU/Linux 9.x (stretch)', OSTYPE.LINUX,  150,'lsb_release -a', []),
        DEBIAN10X('DEBIAN10X', 'Debian GNU/Linux 10.x (buster)', OSTYPE.LINUX,  153,'lsb_release -a', []),
        SUSE11SP4('SUSE11SP4', 'SUSE 11 SP4 Enterprise Server', OSTYPE.LINUX, 48, null, []),
        SUSE12SP3('SUSE12SP3', 'SUSE 12 SP3 Enterprise Server', OSTYPE.LINUX, 51, null, []),
        SUSE12SPX('SUSE12SPX', 'SUSE 12 SPx Enterprise Server', OSTYPE.LINUX, 138, 'cat /etc/os-release', []),
        SUSE15SPX('SUSE15SPX', 'SUSE 12 SPx Enterprise Server', OSTYPE.LINUX, 141, 'cat /etc/os-release', []),
        UBUNTU('UBUNTU', 'Ubuntu', OSTYPE.LINUX, 51, null, []),
        UBUNTU1404('UBUNTU1404', 'Ubuntu 14.04', OSTYPE.LINUX,  54,'lsb_release -a', ['Ubuntu 14.04']),
        UBUNTU1604('UBUNTU1604', 'Ubuntu 16.04', OSTYPE.LINUX,  57,'lsb_release -a', ['Ubuntu 16.04']),
        UBUNTU1610('UBUNTU1610', 'Ubuntu 16.10', OSTYPE.LINUX,  60,'lsb_release -a', ['Ubuntu 16.10']),
        UBUNTU1704('UBUNTU1704', 'Ubuntu 17.04', OSTYPE.LINUX,  63,'lsb_release -a', ['Ubuntu 17.04']),
        UBUNTU1804DSK('UBUNTU1804DSK', 'Ubuntu 18.04 Desktop', OSTYPE.LINUX,  66,'lsb_release -a', ['Ubuntu 18.04 LTS']),
        UBUNTU1804SRV('UBUNTU1804SRV', 'Ubuntu 18.04 Server', OSTYPE.LINUX,  66,'lsb_release -a', ['Ubuntu 18.04 LTS']),
        UBUNTU1910DSK('UBUNTU1910DSK', 'Ubuntu 19.10 Desktop', OSTYPE.LINUX,  143,'lsb_release -a', []),
        UBUNTU2004DSK('UBUNTU2004DSK', 'Ubuntu 20.04 Desktop', OSTYPE.LINUX,  147,'lsb_release -a', []),
        UBUNTU2010DSK('UBUNTU2010DSK', 'Ubuntu 20.10 Desktop', OSTYPE.LINUX,  150,'lsb_release -a', []),
        MLOS('MLOS', 'McAfee Linux OS', OSTYPE.LINUX,  69, null, []),
        MLOS2X('MLOS2X', 'McAfee Linux OS 2.x', OSTYPE.LINUX, 118,'cat /etc/system-release', ['McAfee Linux OS release 2']),
        MLOS32('MLOS32', 'McAfee Linux OS 3.2', OSTYPE.LINUX,  121,'cat /etc/system-release', ['MLOS Production Server 3.2.1']),
        MLOS3X('MLOS3X', 'McAfee Linux OS 3.x', OSTYPE.LINUX, 123,'cat /etc/system-release', ['McAfee Linux release 3']),
        ORL7UEK5('ORL7UEK5', 'Oracle Linux 7 UEK Release 5', OSTYPE.LINUX,  97, 'cat /etc/system-release', ['Oracle Linux Server release 7.0']),
        ORL7X('ORL7X', 'Oracle Linux 7.x', OSTYPE.LINUX,  100, 'cat /etc/system-release', ['Oracle Linux Server release 7.']),
        ORL8X('ORL8X', 'Oracle Linux 8.x', OSTYPE.LINUX,  132, 'cat /etc/system-release', ['Oracle Linux Server release 8.']),
        MAC('MAC', 'Mac OS', OSTYPE.MAC,  72, null, []),
        MAC108('MAC108', 'Mac OS 10.8 Mountain Lion', OSTYPE.MAC, 74, null, []),
        MAC109('MAC109', 'Mac OS 10.9 Mavericks', OSTYPE.MAC, 77, null, []),
        MAC1010('MAC1010', 'OSX 10.10 Yosemite', OSTYPE.MAC, 80, null, []),
        MAC1011('MAC1011', 'OSX 10.11 El Capitan', OSTYPE.MAC, 83, null, []),
        MAC1012('MAC1012', 'macOS 10.12 Sierra', OSTYPE.MAC, 86, null, []),
        MAC1013('MAC1013', 'macOS 10.13 High Sierra', OSTYPE.MAC,  89, null, []),
        MAC1014('MAC1014', 'macOS 10.14 Mojave', OSTYPE.MAC, 91, null, []),
		MAC1015('MAC1015', 'macOS 10.15 Catalina', OSTYPE.MAC, 94, null, []),
        MAC1100('MAC1100', 'macOS 11.00 BigSur', OSTYPE.MAC, 126, null, []),
        MAC1130('MAC1130', 'macOS 11.30 BigSur', OSTYPE.MAC, 177, null, []),
        FEDW3X('FEDW3X', 'Fedora Workstation Release 3.x', OSTYPE.LINUX, 165,'cat /etc/system-release', ['Fedora release 3']),
        FEDS3X('FEDS3X', 'Fedora Server Release 3.x', OSTYPE.LINUX, 168,'cat /etc/system-release', ['Fedora release 3']),
        AMZ2017('AMZ2017', 'Amazon LINUX 2 Onprem', OSTYPE.LINUX, 171,'cat /etc/system-release', ['Amazon Linux 2']),
        AMZ2018('AMZ2018', 'Amazon LINUX 2 Onprem', OSTYPE.LINUX, 174,'cat /etc/system-release', ['Amazon Linux 2']),
        WIN11('WIN11', 'Windows 11', OSTYPE.WINDOWS,178,'ver', ['10.0.22000']),
        MAC12X('MAC12X', 'macOS 12X Monterey', OSTYPE.MAC, 180, null, []),
        WINSRVNEXT('WINSRVNEXT', 'Microsoft Windows Server V-Next', OSTYPE.WINDOWS,183, 'systeminfo', ['server 2022']),
        WIN1021H2('WIN1021H2', 'Windows 10 2021 Second Half', OSTYPE.WINDOWS,136, 'ver', ['10.0.19044']),
        MAC11X('MAC11X', 'macOS 11.x BigSur', OSTYPE.MAC, 189, null, []),
        UBUNTU2104('UBUNTU2104', 'Ubuntu 21.04', OSTYPE.LINUX,  192,'lsb_release -a', ['Ubuntu 21.04']),
        UBUNTU2110('UBUNTU2110', 'Ubuntu 21.10', OSTYPE.LINUX,  193,'lsb_release -a', ['Ubuntu 21.10']),
        MINT18X('MINT18X', 'Linux Mint 18.x', OSTYPE.LINUX,  66,'lsb_release -a', ['Linux Mint 18.x']),
        MINT20X('MINT20X', 'Linux Mint 20.x', OSTYPE.LINUX,  147,'lsb_release -a', ['Linux Mint 20.x']),
        WINVD11('WINVD11', 'Windows 11 Virtual Desktop', OSTYPE.WINDOWS, 179,'systeminfo', ['22000']),
		WIN1122H2('WIN1122H2', 'Windows 11 2022 Second Half', OSTYPE.WINDOWS,196,'ver', ['XXXXXXXX']),
        WIN11SA('WIN11SA', 'Windows 11 SA', OSTYPE.WINDOWS,200,'ver', ['XXXXXXXX']),
        UBUNTU2204DSK('UBUNTU2204DSK', 'Ubuntu 22.04 Desktop', OSTYPE.LINUX,  204,'lsb_release -a', []),
        WINVD1122H2('WINVD1122H2', 'Windows 11 22H2 Virtual Desktop', OSTYPE.WINDOWS, 183,'ver', ['10.0.22598']),
        DEBIAN11X('DEBIAN11X', 'Debian GNU/Linux 11.x (bullseye)', OSTYPE.LINUX,  186,'lsb_release -a', []),
        REDHAT9X('REDHAT9X', 'RedHat 9.x', OSTYPE.LINUX,  50, 'cat /etc/redhat-release', ['Red Hat Enterprise Release 9']),
        WIN1022H2('WIN1022H2', 'Windows 10 2022 Second Half', OSTYPE.WINDOWS,137, 'ver', ['10.0.19045']),
        WINVD1022H2('WINVD1022H2', 'Windows 10 22H2 Virtual Desktop', OSTYPE.WINDOWS, 138,'ver', ['10.0.19045']),
        ORL9X('ORL9X', 'Oracle Linux 9.x', OSTYPE.LINUX,  133, 'cat /etc/system-release', ['Oracle Linux Server release 9.']),
        MAC13X('MAC13X', 'macOS 13X Ventura', OSTYPE.MAC, 181, null, []),
        WIN10LTSBX('WIN10LTSBX', 'Microsoft Windows 10 Enterprise LTSB', OSTYPE.WINDOWS,163, 'ver', ['10.0.10240']),
        WIN10LTSCX('WIN10LTSCX', 'Microsoft Windows 10 Enterprise LTSC', OSTYPE.WINDOWS,139, 'ver', ['10.0.17763']),
        WIN11IP('WIN11IP', 'Windows 11 Insider Preview', OSTYPE.WINDOWS,197,'ver', ['XXXXXXXX']),
        ROCKY8X('ROCKY8X', 'Rocky 8.x', OSTYPE.LINUX,  205, 'cat /etc/os-release', ['Rocky Linux 8']),
        ROCKY9X('ROCKY9X', 'Rocky 9.x', OSTYPE.LINUX,  206, 'cat /etc/os-release', ['Rocky Linux 9']),
        OPSUSE15X('OPSUSE15X', 'Open SUSE 15 X', OSTYPE.LINUX, 207, 'cat /etc/os-release', []),
        KALIX('KALIX', 'Kali Linux', OSTYPE.LINUX, 209, 'cat /etc/os-release', []),
        ALMA8X('ALMA8X', 'Alma Linux 8.x', OSTYPE.LINUX,  216, 'cat /etc/os-release', ['Alma Linux 8']),
        ALMA9X('ALMA9X', 'Alma Linux 9.x', OSTYPE.LINUX,  216, 'cat /etc/os-release', ['Alma Linux 9']),
        MINT21X('MINT21X', 'Linux Mint 21.x', OSTYPE.LINUX,  148,'lsb_release -a', ['Linux Mint 21.x']),
        MAC14X('MAC14X', 'macOS 14X Sonoma', OSTYPE.MAC, 184, null, []),
        ORL6X('ORL6X', 'Oracle Linux 6.x', OSTYPE.LINUX,  38, 'cat /etc/os-release', ['Cracle Linux Server release 6']),
        WIN1123H2('WIN1123H2', 'Windows 11 2023 Second Half', OSTYPE.WINDOWS,198,'ver', ['XXXXXXXX']),
        WIN11IOT2X('WIN11IOT2X', 'Windows 11 IoT', OSTYPE.WINDOWS,210,'ver', ['XXXXXXXX']),
        FBSD13X('FBSD13X', 'FreeBSD Linux 13', OSTYPE.LINUX, 211, 'cat /etc/os-release', []),
        DEBIAN12X('DEBIAN12X', 'Debian GNU/Linux 12.x (Bookworm)', OSTYPE.LINUX,  194,'lsb_release -a', []),
        UBUNTU2304DSK('UBUNTU2304DSK', 'Ubuntu 23.04 Desktop', OSTYPE.LINUX,  300,'lsb_release -a', []),
        UBUNTU2310DSK('UBUNTU2310DSK', 'Ubuntu 23.10 Desktop', OSTYPE.LINUX,  300,'lsb_release -a', []),
        UBUNTU2304('UBUNTU2304', 'Ubuntu 23.04 Server', OSTYPE.LINUX,  300,'lsb_release -a', []),
        UBUNTU2310('UBUNTU2310', 'Ubuntu 23.10 Server', OSTYPE.LINUX,  300,'lsb_release -a', []),
        AMZ202X('AMZ202X', 'Amazon LINUX 202X Onprem', OSTYPE.LINUX, 175,'cat /etc/system-release', ['Amazon Linux 2']),
        MAC15X('MAC15X', 'macOS 15X Sequoia', OSTYPE.MAC, 188, null, []),
        UBUNTU2404DSK('UBUNTU2404DSK', 'Ubuntu 24.04 Desktop', OSTYPE.LINUX, 301,'lsb_release -a', []),
        WIN1124H2('WIN1124H2', 'Windows 11 2024 Second Half', OSTYPE.WINDOWS, 303,'ver', ['XXXXXXXX']),
        WIN1124H2HP('WIN1124H2HP', 'Windows 11 2024 Second Half Hotpatch', OSTYPE.WINDOWS, 303,'ver', ['XXXXXXXX']),
        WIN1124H2ARM('WIN1124H2ARM', 'Windows 11 2024 Second Half ARM', OSTYPE.WINDOWS, 303,'ver', ['XXXXXXXX']),
        WIN11LTSC2X('WIN11LTSC2X', 'Windows 11 LTSC 2024', OSTYPE.WINDOWS, 304,'ver', ['XXXXXXXX']),
        WIN2K25('WIN2K25', 'Windows Server 2025', OSTYPE.WINDOWS, 181,'systeminfo', ['server 2025']),
        WIN2K25HP('WIN2K25HP', 'Windows Server 2025 Hotpatch', OSTYPE.WINDOWS, 182,'systeminfo', ['server 2025']),
        WIN2K25CORE('WIN2K25CORE', 'Windows Server 2025 Standard', OSTYPE.WINDOWS, 183,'systeminfo', ['server 2025']),
        SLOS1X('SLOS1X', 'Skyhigh Linux OS 1.X', OSTYPE.LINUX,  176, null, []),
        WIN11IOSC24('WIN11IOSC24', 'Windows 11 IoT LTSC 2024', OSTYPE.WINDOWS,212,'ver', ['XXXXXXXX']),
        WIN1125H2('WIN1125H2', 'Windows 11 2025 H2', OSTYPE.WINDOWS, 306,'ver', ['XXXXXXXX']),
        REDHAT10X('REDHAT10X', 'RedHat 10.x', OSTYPE.LINUX,  52, 'cat /etc/redhat-release', ['Red Hat Enterprise Release 10']),
        MAC26X('MAC26X', 'macOS 26X Tahoe', OSTYPE.MAC, 189, null, []),
        ALMA10X('ALMA10X', 'Alma Linux 10.x', OSTYPE.LINUX,  217, 'cat /etc/os-release', ['Alma Linux 10']),
        ROCKY10X('ROCKY10X', 'Rocky 10.x', OSTYPE.LINUX,  207, 'cat /etc/os-release', ['Rocky Linux 10']),
        DEBIAN13X('DEBIAN13X', 'Debian GNU/Linux 13.x (Trixie)', OSTYPE.LINUX,  195,'lsb_release -a', []),
        WIN1125H2ARM('WIN1125H2ARM', 'Windows 11 2025 H2', OSTYPE.WINDOWS, 307,'ver', ['XXXXXXXX']),
        ORL10X('ORL10X', 'Oracle Linux 10.x', OSTYPE.LINUX,  133, 'cat /etc/system-release', ['Oracle Linux Server release 10.']),
        UBUNTU2504DSK('UBUNTU2504DSK', 'Ubuntu 25.04 Desktop', OSTYPE.LINUX, 301,'lsb_release -a', []),
        UBUNTU2510DSK('UBUNTU2510DSK', 'Ubuntu 25.10 Desktop', OSTYPE.LINUX, 302,'lsb_release -a', []),
        OPSUSE16X('OPSUSE16X', 'Open SUSE 16 X', OSTYPE.LINUX, 208, 'cat /etc/os-release', []),
        WIN1126H1ARM('WIN1126H1ARM', 'Windows 11 2026 H1', OSTYPE.WINDOWS, 308,'ver', ['XXXXXXXX']),
        WIN1126H1('WIN1126H1', 'Windows 11 2026 H1', OSTYPE.WINDOWS, 309,'ver', ['XXXXXXXX']),
        WIN1125H2HP('WIN1125H2HP', 'Windows 11 2025 Second Half Hotpatch', OSTYPE.WINDOWS, 303,'ver', ['XXXXXXXX']),
        SUSE16SPX('SUSE16SPX', 'SUSE 16 SPx Enterprise Server', OSTYPE.LINUX, 142, 'cat /etc/os-release', []),
        UBUNTU2604('UBUNTU2604', 'Ubuntu 26.04', OSTYPE.LINUX,  192,'lsb_release -a', ['Ubuntu 26.04']),
        MAC27X('MAC27X', 'macOS 27X Golden Gate', OSTYPE.MAC, 189, null, []),
        WIN1126H2('WIN1126H2', 'Windows 11 2026 H2', OSTYPE.WINDOWS, 306,'ver', ['XXXXXXXX']),
        WIN1126H2ARM('WIN1126H2ARM', 'Windows 11 2026 Second Half ARM', OSTYPE.WINDOWS, 303,'ver', ['XXXXXXXX']),
        FBSD10X('FBSD10X', 'FreeBSD Linux 10', OSTYPE.LINUX, 211, 'cat /etc/os-release', []),
        FBSD11X('FBSD11X', 'FreeBSD Linux 11', OSTYPE.LINUX, 211, 'cat /etc/os-release', []),
        FBSD12X('FBSD12X', 'FreeBSD Linux 12', OSTYPE.LINUX, 211, 'cat /etc/os-release', []),
        FBSD14X('FBSD14X', 'FreeBSD Linux 14', OSTYPE.LINUX, 211, 'cat /etc/os-release', []),
        UNKNOWN('UNKNOWN', 'Unknown', OSTYPE.UNKNOWN,0, null, []),

        final String id;
        final String desc;
        final OSTYPE ostype;
        final Integer order;
        final String detectionCmd
        final ArrayList<String> expectedStrs
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ osVersion ->
                map.put(osVersion.id, osVersion)
            }
        }

        private OSVERSION(String id, String desc, OSTYPE ostype, Integer order, String detCmd, ArrayList<String> expectStr) {
            this.id = id;
            this.desc = desc;
            this.ostype = ostype;
            this.order = order;
            this.detectionCmd = detCmd
            this.expectedStrs = expectStr as ArrayList<String>
        }

        static OSVERSION getOSVersionEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum PROVISION_TYPE {
        WADK('WADK', 'WADK'),
        AWS('AWS', 'Amazon Web Services'),
        AZURE('AZURE', 'Windows Azure'),
        GCP('GCP', 'Google Cloud Platform'),
        VSPHERE('VSPHERE', 'VMWare vSphere'),
        VSPHERE_WINARM( 'WINARM', 'VMWare vSphere Windows ARM'),
        PARALLELS( 'PARALLELS', 'Parallels for Mac'),
        NO_OP('NO_OP', 'No Operation')

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ provisionType ->
                map.put(provisionType.id, provisionType)
            }
        }

        private PROVISION_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static PROVISION_TYPE getProvisionTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum ROLE_TYPE {
        // FIXME: Provide a default for each property
        // ID, Desc, AppServer clazz, product name, path search string, delayProvision
        ACTIVEDIRECTORY('ACTIVEDIRECTORY', 'Active Directory Handler', null, 'ActiveDirectory', null),
        AGENTHANDLER('AGENTHANDLER', 'Agent Handler', 'AgentHandler', 'AGENTHANDLER', null),
        APPCREATOR('APPCREATOR', 'Applicance Creator', null, null, null, false, true),
        ATDSERVER('ATDSERVER', 'ATD Server', 'ATDServer', 'ATD', 'ATDServer', true),
        ATDINSTALL('ATDINSTALL', 'ATD Server', 'ATDServer', 'ATD_Install', 'ATDServer', true),
        ATD('ATD', 'ATD Server', 'ATDServer', 'ATDServer', 'ATDServer', true),
        CLIENT('CLIENT', 'Endpoint', null, null, null),
        CONTROLLER('CONTROLLER', 'Automation Controller', null, null, null, false, false),
        DATABASE('DATABASE', 'Database', 'Database', 'Database', null),
        DXLBROKER('DXLBROKER', 'DXL Broker', 'DXLBroker', 'DXL', 'DXLBroker', true),
        EPO('EPO', 'ePO Server', null, null, null),
        HXSERVER('HXSERVER', 'Fireeye HX Server', 'HXServer', 'HXServer,HXServerProd,HXServerDev,HXServerBeta,HXServerDvp', 'HXServer,HXServerProd,HXServerDev,HXServerBeta,HXServerDvp', true),
        NXSERVER('NXSERVER', 'Fireeye NX Server', 'NXServer', 'NXServer,NXServerDev', 'NXServer,NXServerDev', true),
        VXSERVER('VXSERVER', 'Fireeye VX Server', 'VXServer', 'VXServer,VXServerDev', 'VXServer,VXServerDev', true),
        EXSERVER('EXSERVER', 'Fireeye EX Server', 'EXServer', 'EXServer,EXServerDev', 'EXServer,EXServerDev', true),
        CMSSERVER('CMSSERVER', 'Fireeye CMS Server', 'CMSServer', 'CMSServer,CMSServerDev', 'CMSServer,CMSServerDev', true),
        MVISION_EPO('MVISION_EPO', 'MVISION EPO Server', 'MVisionEPOSetupExe', null, null),
        MARSERVER('MARSERVER', 'MAR Server', 'MARServer', 'Perinola', 'MAR', true),
        MWG('MWG', 'MWG Server', 'MWG', 'MWG', null),
        TDMSERVER('TDMSERVER', 'TIE/DXL/MAR Server', 'TDMServer', 'TDM_Server', 'TDMServer', true),
        TIESERVER('TIESERVER', 'TIE Server', 'TIEServer', 'JTI_Server', 'TIEServer', true),
        SWG('SWG', 'SWG', 'SWGServer', 'SWG', 'SWG', true),
        INTEROPJMS('INTEROPJMS', 'JMS Server', null, 'InteropTool', null),
        INTEROPJMA('INTEROPJMA', 'JMA Agent', null, 'InteropTool', null),
        IOL('IOL', 'IOL Pkt Gen', null, 'null', null),
        INTEROPREAPER('INTEROPREAPER', 'JMA Reaper', null, 'InteropTool', null),
        INTEROPCAAS('INTEROPCAAS', 'CAAS Server', null, 'CAAS', null),
        INTEROPBSTAR('INTEROPBSTAR', 'BSTAR Server', null, 'BSTAR', null),
        BLS('BLS', 'BLS', null, 'BLS', null),
        BAX('BAX', 'BAX', null, 'BAX', null),
        SIEM('SIEM', 'SIEM Server', 'SIEMServer', 'SIEM', 'SIEM', true),
        SOSERVER('SOSERVER', 'Security Orchestrator Server', 'SOServer', 'SOServer', 'SOServer', true),
        EDRSERVER('EDRSERVER', 'EDR Open Search Cluster', 'EDRTelemetryStorageVirtualAppliance', 'EDRTelemetryStorageVirtualAppliance', 'EDRTelemetryStorageVirtualAppliance', true),
        EXCHANGESERVER('EXCHANGESERVER', 'Exchange Server Machine', null, 'ExchangeServer2019', null),
        VLANROUTER('VLANROUTER', 'VLan Router', null, 'VLanRouter', null),
        STAGEDEVONLY('STAGEDEVONLY', 'DEVONLY machine', 'StageDevOnly', 'StageDevOnly', 'StageDevOnly'),
        UNKNOWN('UNKNOWN', 'Unknown', null, null, null),

        final String id;
        final String desc;
        final String appServer;
        final String product
        final String path
        final boolean delayProvision
        final boolean isInfrastructure
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ roleType ->
                map.put(roleType.id, roleType)
            }
        }

        private ROLE_TYPE(String id, String desc, String appserver, String product, String path, boolean delayProvision = false, boolean isInfrastructure = false) {
            this.id = id;
            this.desc = desc;
            this.appServer = appserver
            this.product = product
            this.path = path
            this.delayProvision = delayProvision
            this.isInfrastructure = isInfrastructure
        }

        static ROLE_TYPE getRoleTypeEnum(String id) {
            map[id.toUpperCase()]
        }

        static ROLE_TYPE getRoleTypeEnumFromProductName(String productName) {
            if(productName != null) {
                //noinspection UnnecessaryQualifiedReference
                for (ROLE_TYPE oneRole : ROLE_TYPE.values()) {
                    if (oneRole.product != null && oneRole.product.split(",").any({it.toLowerCase() == productName.toLowerCase()})) {
                        return oneRole
                    }
                }
            }
            return null
        }

        static ROLE_TYPE getRoleTypeEnumFromIsoName(String path) {
            if(path != null) {
                //noinspection UnnecessaryQualifiedReference
                for (ROLE_TYPE oneRole : ROLE_TYPE.values()) {
                    if (oneRole.path != null && oneRole.path.split(",").any({path.toLowerCase().contains(it.toLowerCase())})) {
                        return oneRole
                    }
                }
            }
            return null
        }
    }

    static enum FATAL_CATEGORY {
        INFRASTRUCTURE_FAILURE("INFRASTRUCTURE_FAILURE", "Failed to deploy an Infrastructure item."),
        DEPENDENT_INFRASTRUCTURE_FAILURE("DEPENDENT_INFRASTRUCTURE_FAILURE", "Dependent Infrastructure caused this failure."),
        INVALID_CONFIG_FAILURE("INVALID_CONFIG_FAILURE", "Configuration was invalid."),
        SOFTWARE_DEPLOYMENT_FAILURE("SOFTWARE_DEPLOYMENT_FAILURE", "Failed to deploy requested software."),
        TEST_WRAPPER_FAILURE("TEST_WRAPPER_FAILURE", "Test wrapper failed to run successfully."),
        FORCE_FAILURE("FORCE_FAILURE", "Fail gracefully at the start of provision pod."),
        SUCCESS("SUCCESS", "All actions completed successfully."),
        UNKNOWN("UNKNOWN", "Unknown status.")

        final String id
        final String desc
        static final Map map

        static {
            map = [:] as TreeMap
            values().each{ fatalCategory ->
                map.put(fatalCategory.id, fatalCategory)
            }
        }

        private FATAL_CATEGORY(String id, String desc) {
            this.id = id
            this.desc = desc
        }
    }

    static enum FATAL_MESSAGE {
        AASDKDEPLOY("AASDKDEPLOY", "Failed to Install or Start AASDK Service %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        APPLAYERDEPLOY("APPLAYERDEPLOY", "Deploy Failure - %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYER_TIMEOUT("APPLAYER_TIMEOUT", "Deploy Failure - %%ITEM%% TIMED OUT %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYEREXCEPTION("APPLAYEREXCEPTION", "A deployment exception occurred; %%ITEM%% %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        MADEPLOY("MADEPLOY", "MA not called Home %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYER_CONFIG("APPLAYER_CONFIG", "Failed to Configure %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYER_INSTALL("APPLAYER_INSTALL", "Failed to Install %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYER_VALIDATE("APPLAYER_VALIDATE", "Failed to Validate %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYERITEMS_VALIDATE("APPLAYERITEMS_VALIDATE", "Failed to Validate %%ITEM%% and %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        APPLAYERLOCATE("APPLAYERLOCATE", "Failed to Locate %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        APPLICATION_BOOTSTRAP("APPLICATION_BOOTSTRAP", "Unable to bootstrap %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        EPODEPLOY("EPODEPLOY", "Failed to deploy EPO %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        MVISIONEPODEPLOY("MVISIONEPODEPLOY", "Failed to deploy MVISION_EPO %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        GATEWAYTIMEOUT("GATEWAYTIMEOUT", "Failed to deploy %%ITEM%% due to 504 Gateway timeout on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        EPOEXTENSIONCHECKIN("EPOEXTENSIONCHECKIN", "Extension checkin failure - %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        MISSINGEXTENSION("MISSINGEXTENSION", "Requested extension %%ITEM%% not checked into %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        EPOPACKAGECHECKIN("EPOPACKAGECHECKIN", "Failed to check in ePO Package %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        EPO_REMOTE_COMMAND("EPO_REMOTE_COMMAND", "Failed to execute ePO Remote Command %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        FILE_DOWNLOAD("FILE_DOWNLOAD", "Unable to download %%ITEM%% from %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        FILE_UPLOAD("FILE_UPLOAD", "Unable to upload %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        INVALIDJSON("INVALIDJSON", "The JSON was invalid %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INVALID_CONFIG_FAILURE),
        INFRASTRUCTURE_GENERIC("INFRASTRUCTURE_GENERIC", "Machines failed to %%ITEM%%. %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        DEPENDENT_INFRASTRUCTURE("DEPENDENT_INFRASTRUCTURE", "Dependent Infrastructure failed or is unreachable %%ITEM%%. %%TARGET%%", FATAL_CATEGORY.DEPENDENT_INFRASTRUCTURE_FAILURE),
        JQM("JQM_FAILURE", "Unable to update JQM with the following crucial information: %%ITEM%%.", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        NRADEPLOY("NRADEPLOY", "Failed to deploy the Native Rest Agent to %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        PROVISION("PROVISION", "Failed to Provision %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        PRODUCT_CONFIG("PRODUCT_CONFIG", "Failed to configure product %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        PROCESSEXECUTION("PROCESSEXECUTION", "Failed to execute %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        TESTCERDEPLOY("TESTCERDEPLOY", "Failed to Install Test Certs %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        POD_VALIDATE("POD_VALIDATE", "Failed to Validate %%ITEM%% on %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        VSPHERE("VSPHERE", "VSphere failure. %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        TINTRI("TINTRI", "Tintri failure. %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        TENANTCREATION("TENANTCREATION", "Failed to create tenant %%ITEM%% ", FATAL_CATEGORY.DEPENDENT_INFRASTRUCTURE_FAILURE),
        TENANTACTIVATION("TENANTACTIVATION", "Failed to activate tenant %%ITEM%% ", FATAL_CATEGORY.DEPENDENT_INFRASTRUCTURE_FAILURE),
        POD_STORAGE("POD_STORAGE", "Failed to store the POD. %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        POD_TEARDOWN("POD_TEARDOWN", "Failed to delete the POD. %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        SNAPSHOT("SNAPSHOT", "Failed snapshot in %%ITEM%% with %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        SQLDEPLOY("SQLDEPLOY", "Failed to deploy SQL %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        SUVPDEPLOY("SUVPDEPLOY", "Failed to deploy SUVP %%ITEM%% to %%TARGET%%", FATAL_CATEGORY.SOFTWARE_DEPLOYMENT_FAILURE),
        TEST_WRAPPER_FAILURE("TEST_WRAPPER_FAILURE", "Test Wrapper failed to execute successfully. %%ITEM%%", FATAL_CATEGORY.TEST_WRAPPER_FAILURE),
        TEST_WRAPPER_DEPLOY_FAILURE("TEST_WRAPPER_DEPLOY_FAILURE", "Failed to deploy Test Wrapper Build. %%ITEM%%", FATAL_CATEGORY.TEST_WRAPPER_FAILURE),
        CDA_UPGRADE_FAILURE("CDA_UPGRADE_FAILURE", "Failed to upgrade the CDA environment. %%ITEM%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        CREDENTIALS_FAILURE("CREDENTIALS_FAILURE", "Failed to retrieve the credentials for the current JOB.", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        INVALID_CONFIG("INVALID_CONFIG", "This Configuration is invalid %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INVALID_CONFIG_FAILURE),
        PRODUCT_COMPATIBILITY("PRODUCT_COMPATIBILITY", "Product Compatability issue %%ITEM%% %%TARGET%%", FATAL_CATEGORY.INVALID_CONFIG_FAILURE),
        WINDOWS_CRASH_FAILURE("WINDOWS_CRASH_FAILURE", "A Windows crash dump file %%ITEM%% was found on %%TARGET%%", FATAL_CATEGORY.INFRASTRUCTURE_FAILURE),
        FORCE_POD_FAILURE('FORCE_POD_FAILURE', "%%ITEM%%", FATAL_CATEGORY.FORCE_FAILURE),
        SUCCESS("SUCCESS", "%%ITEM%%", FATAL_CATEGORY.SUCCESS),
        UNKNOWN("UNKNOWN", "Unable to determine job status.", FATAL_CATEGORY.UNKNOWN),
        EXCEPTION("EXCEPTION", "Exception encountered: %%ITEM%%", FATAL_CATEGORY.UNKNOWN)

        final String id
        final String desc
        final FATAL_CATEGORY fatalCategory
        static final Map map

        static {
            map = [:] as TreeMap
            values().each{ fatalMessage ->
                map.put(fatalMessage.id, fatalMessage)
            }
        }

        private FATAL_MESSAGE(String id, String desc, FATAL_CATEGORY fatalCategory) {
            this.id = id
            this.desc = desc
            this.fatalCategory = fatalCategory
        }

        static FATAL_MESSAGE getFatalEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum LOG_FILENAMES {
        INSTALLAASDKSERVICE("Install-AASDK-Service", "Install-AASDK-Service"),
        AASDKSERVICE("AASDK-Service", "AASDK-Service"),
        PROVISIONPOD("Provision-Pod", "Provision-Pod"),
        EXECUTETEST("Execute-Test", "Execute-Test"),
        BUILDCONTROLLER("Build-Controller", "Build-Controller"),
        CREATESNAPSHOT("Create-Snapshot", "Create-Snapshot"),
        PROVISIONMACHINES("Provision-Machines", "Provision-Machines"),
        REDMOVE("Red-Move", "Moving machine to Red Lab"),
        REDCONFIGURE("Red-Configure", "Configuring Machines in Red Lab"),
        CLEANENV("Clean-Env", "Clean-Env"),
        DESTROY("Destroy-Pod", "Destroy-Pod"),
        DEFAULT("nps", "default log file name")

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ logLevel ->
                map.put(logLevel.id, logLevel)
            }
        }

        private LOG_FILENAMES(String id, String desC) {
            this.id = id;
            this.desc = desc;
        }

        static LOG_LEVEL getLogLevelEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum LOG_LEVEL {
        OFF("OFF", "Informational level log messages", 0),
        FATAL("FATAL", "Operation resulted in an error", 1),
        //JMA("JMA", "Update message for JMA", 2),
        ERROR("ERROR", "Operation resulted in an error", 3),
        WARN("WARN", "Operation resulted in warning", 4),
        INFO("INFO", "Informational level log messages", 5),
        DEBUG("DEBUG", "Informational level log messages", 6),
        TRACE("TRACE", "Informational level log messages", 7),
        TEST("Test", "Output from Test Wrapper", 8),
        ALL("ALL", "Critical level log messages", 100)

        final String id;
        final String desc;
        final int level;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ logLevel ->
                map.put(logLevel.id, logLevel)
            }
        }

        private LOG_LEVEL(String id, String desc, int level) {
            this.id = id;
            this.desc = desc;
            this.level = level
        }

        static LOG_LEVEL getLogLevelEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum TIMING_TYPE {
        // timing type, description, xunit name
        ITEM_DOWNLOAD("ITEM_DOWNLOAD", "AppLayer Item Download", "Download"),
        APPLICATION_INSTALL("APPLICATION_INSTALL", "Application Installation", "Install"),
        APPLICATION_CONFIGURE("APPLICATION_CONFIGURE", "Application Configure", "Configure"),
        APPLICATION_VALIDATE("APPLICATION_VALIDATE", "Application Validate", "Validate"),
        PACKAGE_CHECKIN("PACKAGE_CHECKIN", "ePO Package Checkin", "Checkin"),
        PACKAGE_DEPLOYMENT("PACKAGE_DEPLOYMENT", "ePO Package Deployment", "Deployment"),
        PACKAGE_CONFIGURE("PACKAGE_CONFIGURE", "ePO Package Configure", "Configure"),
        PACKAGE_VALIDATE("PACKAGE_VALIDATE", "ePO Package Validate", "Validate"),
        EXTENSION_CHECKIN("EXTENSION_CHECKIN", "ePO Extension Checkin", "Checkin"),
        EXTENSION_CONFIGURE("EXTENSION_CONFIGURE", "ePO Extension Configure", "Configure"),
        EXTENSION_VALIDATE("EXTENSION_VALIDATE", "ePO Extension Validate", "Validate"),
        APPSERVER_INSTALL("APPSERVER_INSTALL", "AppServer Installation", "Install"),
        APPSERVER_CONFIGURE("APPSERVER_CONFIGURE", "AppServer Configure", "Configure"),
        APPSERVER_VALIDATE("APPSERVER_VALIDATE", "AppServer Validate", "Validate"),
        SERVICE_INSTALL("SERVICE_INSTALL", "Service Installation", "Install"),
        SERVICE_CONFIGURE("SERVICE_CONFIGURE", "Service Configure", "Configure"),
        SERVICE_VALIDATE("SERVICE_VALIDATE", "Service Validate", "Validate"),

        // Provisioning TODO: add items we want and hook this up in the POD Provision step
        PROVISION("PROVISION", "Machine Provisioning", "Provision"),
        PROVISION_REBOOT("PROVISION_REBOOT", "Machine Provisioning Reboot", "Reboot"),
        PROVISION_NRA("PROVISION_NRA", "Machine Provisioning NRA", "NRA"),

        final String id;
        final String desc;
        final String xunitName;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ timingType ->
                map.put(timingType.id, timingType)
            }
        }

        private TIMING_TYPE(String id, String desc, String xunitName) {
            this.id = id;
            this.desc = desc;
            this.xunitName = xunitName
        }

        static LOG_LEVEL getTimingTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum RESULT_TYPE {
        SUCCESS("SUCCESS", "Operation was successful"),
        INFO("INFO", "Operation was successful"),
        WARNING("WARNING", "Operation completed with warnings"),
        ERROR("ERROR", "Operation resulted in an error"),
        FAILURE("FAILURE", "Operation resulted in failure")

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ resultType ->
                map.put(resultType.id, resultType)
            }
        }

        private RESULT_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static RESULT_TYPE getResultTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum EPO_INSTALL_TYPE {
        INSTALL("Install", "Clean intall ePO"),
        UPGRADE("Upgrade", "Upgrade ePO"),
        HOTFIX("Hotfix", "Apply ePO Nimbus Hotfix")

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ epoInstallType ->
                map.put(epoInstallType.id, epoInstallType)
            }
        }

        private EPO_INSTALL_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static EPO_INSTALL_TYPE getePOInstallTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum PROMOTION_STATE {
        RTW("RTW", "Released to World", 500),
        FORMAL_TESTING_PASSED("FORMAL_TESTING_PASSED", "Formal Testing Passed", 300),
        RTQA("RTQA", "Released to QA", 100),
        UNKOWN("UNKNOWN", "No Idea", -1),

        final String id;
        final String desc;
        final Integer promo;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ deploymentType ->
                map.put(deploymentType.id, deploymentType)
            }
        }

        private PROMOTION_STATE(String id, String desc, int promoState) {
            this.id = id;
            this.desc = desc;
            this.promo = promoState
        }

        static PROMOTION_STATE getPromotionStateEnum(String value) {
            if(value != null && value != "") {
                //noinspection UnnecessaryQualifiedReference
                for (PROMOTION_STATE onePromo : PROMOTION_STATE.values()) {
                    if (value.contains(onePromo.promo.toString())) {
                        return onePromo
                    }
                }
            }
            return UNKOWN
        }
    }

    static enum DEPLOYMENT_TYPE {
        APPLICATION("Application", "A generic application deployment item"),
        APPSERVER("AppServer", "An Application Server Deployment item"),
        BACKENDSERVICE("BackEndService", "An Back end service deployment item"),
        EXTENSION("Extension", "ePO Extension"),
        PACKAGE("Package", "ePO package"),
        HOTFIX("Hotfix", "ePO Hotfix"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ deploymentType ->
                map.put(deploymentType.id, deploymentType)
            }
        }

        private DEPLOYMENT_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static DEPLOYMENT_TYPE getePODeploymentTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum CREDENTIAL_TYPE {

        //If you don;t want to return your credentials as part of GetCredentials() API set hide to true
        ACTIVEDIRECTORY("activedirectory", "active directory credentials", false),
        ATD("atd", "atd account", false),
        ATDWeb("atdweb", "ATD web account", false),
        ATDLICENSE("atdlicense", "ATD license account", false),
        BPS("bps", "bps proxy", false),
        BPSPARTNER("bpspartner", "bps partner", false),
        CACHE("cache", "Cache credentials", true),
        CDASERVICE("cdaservice", "CORPZONE Alternate service account", true),
        CDASERVICEGIT("cdaservicegit", "CORPZONE Alternate service account with Git PAT", true),
        CDASERVICETRELLIXGIT("cdaservicetrellixgit", "CDA Service account with Trellix Git PAT", true),
        CLOUDBRIDGE("cloudbridge","CloudBridge", false),
        CORPZONE("corpzone", "CORPZONE service account", true),
        DATABASE("database", "ePO Database", true),
        DEFAULTCREDS("defaultcreds", "default creds", true),
        ECM("ecm", "ecm api", true),
        EPOUSER("epoUiCreds", "epo", false),
        EPO_DISASTER_RECOVERY("epoDRCreds", "epo", true),
        EPORTALNTLM("eportalNTLM", "eportal", true),
        EPORTALTOKEN("eportalToken", "eportal tokens", true),
        EPORTALDATABASE("eportalDatabase", "eportal database", true),
        EPORTAL_CDA_ON_CDA_CERT("eportalcdaoncdapfx", "import password for CDA-on-CDA PFX file", true),
        ESXHOST("esxHost", "ssh creds for hosts", false),
        DOMAIN("domain", "Windows OS Domain Accounts", false),
        DXL("linux", "DXL Broker account", false),
        EMAIL("email", "AMR E-mail account", false),
        GLOBALDIRECTOR("globaldirector","GD", false),
        FESERVER("hxserver", "HX Server",false),
        INTEL("intel", "Intel service account", true),
        LINUX("linux", "Linux OS Accounts", false),
        MAC("mac", "Mac OS Account", false),
        MACARMHOSTADMIN("macArmHostAdmin", "Mac ARM Host OS admin account", true),
        MACARMVMADMIN("macArmVmAdmin", "Mac ARM VM OS admin account", false),
        MACARMRUSTDESK("macArmRustDesk", "Mac ARM RustDesk account", false),
        MACCACHESHARE("macCacheShare", "Account to access Mac IP files on cache machines", true),
        MAR("linux", "MAR OS Account", false),
        MFS("mfs", "ePO/MFS admin account", false),
        MVISIONOPSADMIN("mvisionopsadmin", "mvision ops user credentials", false),
        MWG("mwg", "MWG OS Account", false),
        NAI("nai", "NAI-CORP service account", true),
        ORBITNODE("orbitnode", "Orbit build node password", true),
        TART("tart", "Mac Mini's", false),
        TIE("linux", "TIE OS Account", false),
        TINTRI("tintri", "Tintri Global Center", true),
        TRELLIXSERVICE("trellixservice", "Trellix internal service account", true),
        LOADBALANCER("loadbalancer","Load Balancer", false),
        VSPHERE("vsphere", "ESX service account", true),
        VSPHERE_READONLY("vsphere_readonly", "ESX readonly service account", false),
        INTEROPJMA("interopjma", "interop JMA DB", true),
        MVISION_OPS_ADMIN("mvisionopsadmin", "MVISION Ops Admin", true),
        SIEM("siem", "siem account", false),
        FIREEYE("fireeyeSvc", "FireEye service account", false)

        final String id;
        final String desc;
        final Boolean hide;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ credentialType ->
                map.put(credentialType.id, credentialType)
            }
        }

        private CREDENTIAL_TYPE(String id, String desc, Boolean hide) {
            this.id = id;
            this.desc = desc;
            this.hide = hide;
        }
    }

    static enum USERPARAM_KEYS {
        OrbitProduct("OrbitProduct", "Orbit Product Name"),
        SourceFolderOverride("SourceFolderOverride", "Source Folder for VM cloning")

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ credentialType ->
                map.put(credentialType.id, credentialType)
            }
        }

        private USERPARAM_KEYS(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }
    }

    static enum APPLAYER_LOCATION {
        CACHE("CACHE", "cache location"),
        ORIGINAL("ORIGINAL","original location"),
        LOCALMIRROR("LOCALMIRROR","local mirror location"),


        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ credentialType ->
                map.put(credentialType.id, credentialType)
            }
        }

        private APPLAYER_LOCATION(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static APPLAYER_LOCATION getPodLocationEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum POD_LOCATION {
        BEA("BEA", "Beaverton"),
        MIC("MIC","McAfee India Center"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ credentialType ->
                map.put(credentialType.id, credentialType)
            }
        }

        private POD_LOCATION(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static POD_LOCATION getPodLocationEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum PODREUSE_SNAPSHOTNAMES {
        POSTPROVISION('postprovision', 'After provisioning snapshot'),
        EPO("epo", "Take snapshot after EPO installation"),
        APPSERVERS("appservers", "Take snapshot after AppServer installation"),
        ENDPOINTPRODUCT("endpointproduct", "Take snapshot after endpoint product to revert "),
        POSTDEPLOY('postdeploy', 'PostDeployment snapshot'),
        POSTDEPLOYRED('postdeployred]', 'PostDeployment to dirty lab snapshot'),
        HOTSPARE('hotspare', 'HotSpare snapshot for Orbit nodes'),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ logLevel ->
                map.put(logLevel.id, logLevel)
            }
        }

        private PODREUSE_SNAPSHOTNAMES(String id, String desC) {
            this.id = id;
            this.desc = desc;
        }

        static PODREUSE_SNAPSHOTNAMES getSnapShotName(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum SVN_SOURCES {
        // POD Location, SVN Source list
        BEA("BEA", ["beasource3.corp.nai.org", "sncsource1.corp.nai.org", "aylsource1.corp.nai.org", "corsource1.corp.nai.org", "bansource3.corp.nai.org"]),
        MIC("MIC", ["bansource3.corp.nai.org", "aylsource1.corp.nai.org", "corsource1.corp.nai.org", "sncsource1.corp.nai.org", "beasource3.corp.nai.org"]),

        final String id;
        final ArrayList<String> desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ cdaEnv ->
                map.put(cdaEnv.id, cdaEnv)
            }
        }

        private SVN_SOURCES(String id, ArrayList<String> desc) {
            this.id = id;
            this.desc = desc;
        }

        static SVN_SOURCES getSVNSourcesEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum CDA_ENVIRONMENT {
        // POD Type, Description
        DEV("DEV","Development Environment"),
        STAGING("STAGING","Staging Environment"),
        PRODUCTION("PRODUCTION","Production Environment"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ cdaEnv ->
                map.put(cdaEnv.id, cdaEnv)
            }
        }

        private CDA_ENVIRONMENT(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static POD_TYPE getCdaEnvironmentEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum POD_TYPE {
        // POD Type, Description, isCloud, isMvisionEpo
        GENERIC_CLOUD("GENERIC_CLOUD","Generic cloud pod", true, false),
        DYNAMIC_ENDPOINT("DYNAMIC_ENDPOINT","DE onPrem pod", false, false),
        EDE_POD("EDE_POD","onPrem EDE Pod", false, false),
        MVISION_EPO_AWS("MVISION_EPO_AWS","MvisionEPO  cloud pod", false, true),
        GENERIC_ONPREM("GENERIC_ONPREM", "OnPrem pod", false, false),
        ORBIT_NODE("ORBIT_NODE", "Orbit build node", false, false),
        CDA_UPGRADE("CDA_UPGRADE", "CDA environment upgrade", false, false),
        STAGE_UPGRADE("STAGE_UPGRADE","CDA Staging environment upgrade or full DB restore", false, false),
        PROD_UPGRADE("PROD_UPGRADE","CDA Production environment upgrade", false, false),
        CDA_ON_CDA("CDA_ON_CDA", "CDA on CDA", false, false),
        UPDATE_BASE_IMAGES("UPDATE_BASE_IMAGES", "CDA Base Image Update", false, false),
        TEST_NODE("TEST_NODE", "Test node", false, false),
        DIRTY_LAB("DIRTY_LAB", "Dirty lab pod", false, false),
        DIRTY_LAB_AVENGINE("DIRTY_LAB_AVENGINE", "AVEngine dirty lab pod", false, false),
        UNKNOWN("UNKNOWN", "Unknown pod type", false, false)


        final String id;
        final String desc;
        //@Deprecated
        //final boolean cloud;
        final boolean mvision_epo
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ podType ->
                map.put(podType.id, podType)
            }
        }

        private POD_TYPE(String id, String desc, boolean isCloud, boolean isMvisionEpo) {
            this.id = id;
            this.desc = desc;
            this.mvision_epo = isMvisionEpo;
        }

        static POD_TYPE getPodTypeEnum(String id) {
            if(id == null || !map.keySet().contains(id.toUpperCase())) {
                Constants.POD_TYPE.UNKNOWN
            } else {
                map[id.toUpperCase()]
            }
        }
    }

    static enum IOPS_SET_POINT {
        // IOPs set point, Description
        CLONE("CLONE","Set the IOPs when cloning the vm"),
        POST_CLONE("POST_CLONE","Set the IOPs right after cloning the vm"),
        POST_APPLAYER("POST_APPLAYER","Set the IOPs right after installing the Apps"),
        POST_WRAPPER("POST_WRAPPER","Set the IOPs right after running the test wrapper"),
        UNKNOWN("UNKNOWN","value is not set"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ setPoint ->
                map.put(setPoint.id, setPoint)
            }
        }

        private IOPS_SET_POINT(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static IOPS_SET_POINT getIOPsSetPointEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum DNS_NAME {
        // DNS name , VIP
        AH("AH","ah"),
        BPS_ACCOUNT("BPS_ACCOUNT","account"),
        BPS_APIS("BPS_APIS","bpsapis", "BPS_ACCOUNT"),
        BPS_BPS("BPS_BPS","bps"),
        BPSCHEF("BPSCHEF","BPSCHEF"),
        BPS_CONTENT("BPS_CONTENT","content", "BPS_ACCOUNT"),
        BPS_LOGIN("BPS_LOGIN","login", "BPS_ACCOUNT"),
        BPS_SERVICES("BPS_SERVICES","services", "BPS_ACCOUNT"),
        BPS_SSO("BPS_SSO","sso", "BPS_ACCOUNT"),
        BPS_PARTNERS("BPS_PARTNERS","partners"),
        DXL("DXL", "DXLGroup"),
        EPO_NOTIFY("EPO_NOTIFY","ui-notify"),
        FILE("FILE", "sw"),
        GD_MANAGE("GD_MANAGE","manage"),
        GD_NOTIFY("GD_NOTIFY","notify"),
        IDSINT("IDSINT","idsinternal"),
        IDSEXT("IDSEXT","idsexternal")


        final String dnsID;
        final String dnsName;
        final String masterDns
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{
                map.put(it.dnsID, it.dnsName)
            }
        }

        private DNS_NAME(String dnsID, String dnsName, String masterDns = "") {
            this.dnsID = dnsID
            this.dnsName = dnsName
            this.masterDns = masterDns
        }

        static String getDNSname(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum EXTERNAL_SERVICES {
        // Name , Description
        WEBSAAS("WEBSAAS","webSaas Lab Service"),


        final String serviceID;
        final String Description;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{
                map.put(it.serviceID, it.Description)
            }
        }

        private EXTERNAL_SERVICES(String serviceID, String Description) {
            this.serviceID = serviceID;
            this.Description = Description;
        }

        static String getServiceID(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum JOB_STATUS {
        NONE('NONE', 'None'),
        ABANDONED('ABANDONED', 'Abanonded'),
        COMPLETED('COMPLETED', 'Completed'),
        FAILED('FAILED', 'Failed'),
        INPROGRESS('INPROGRESS', 'In Progress'),
        WAITING('WAITING', 'Waiting'),
        TIMEDOUT('TIMEDOUT', 'Timedout'),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ provisionType ->
                map.put(provisionType.id, provisionType)
            }
        }

        private JOB_STATUS(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static JOB_STATUS getProvisionTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum SERIAL_PORT_TYPE {
        DEVICE("DEVICE", "Physical Serial Port"),
        PIPE("PIPE","Named Pipe Serial Port"),
        UNKNOWN("UNKNOWN","value is not set or serical port type is not supported"),

        final String id;
        final String desc;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ portType ->
                map.put(portType.id, portType)
            }
        }

        private SERIAL_PORT_TYPE(String id, String desc) {
            this.id = id;
            this.desc = desc;
        }

        static POD_LOCATION getSerialPortType(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum TEAMS_CHANNEL {
        PRODUCTION('PRODUCTION', 'url goes here'),
        STAGING('STAGING', 'url goes here'),
        STAGE_UPGRADE('STAGE_UPGRADE', 'url goes here'),
        CONTINUOUS_DELIVERY('CONTINUOUS_DELIVERY', 'url goes here'),
        NRA_REACHABILITY_TEST('NRA_REACHABILITY_TEST', 'url goes here'),

        final String id;
        final String url;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ provisionType ->
                map.put(provisionType.id, provisionType)
            }
        }

        private TEAMS_CHANNEL(String id, String url) {
            this.id = id;
            this.url = url;
        }

        static JOB_STATUS getProvisionTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static enum CHAT_SPACE {
        PRODUCTION('PRODUCTION', 'https://chat.googleapis.com/v1/spaces/AAAAwETB-Hs/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=tjfW6dnSxpyEmDM-bPn0slrTeZ_ONvGLNI00vMAyfWA'),
        STAGING('STAGING', 'https://chat.googleapis.com/v1/spaces/AAAAhLJAkno/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=fiNnH-__x4j1yuUbI4qTSWdoso11V8UqrarF5hLOf_0'),
        CONTINUOUS_DELIVERY('CONTINUOUS_DELIVERY', 'https://chat.googleapis.com/v1/spaces/AAAA5uB5fBg/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=028TDGCM7aVIT_FZqyRdA5cd5dvasLyDfx4BoclwdgE'),
        NRA_REACHABILITY_TEST('NRA_REACHABILITY_TEST', 'https://chat.googleapis.com/v1/spaces/AAAAyWYqd1c/messages?key=AIzaSyDdI0hCZtE6vySjMm-WEfRq3CPzqKqqsHI&token=YVVAjhNhU9qZMidamSuagK78E4LHlpjyRYC5Z6H9lBM'),

        final String id;
        final String url;
        static final Map map;

        static {
            map = [:] as TreeMap
            values().each{ provisionType ->
                map.put(provisionType.id, provisionType)
            }
        }

        private CHAT_SPACE(String id, String url) {
            this.id = id;
            this.url = url;
        }

        static JOB_STATUS getProvisionTypeEnum(String id) {
            map[id.toUpperCase()]
        }
    }

    static ArrayList<String> skipUpdateList() {
        return [
                "CDA-2K16CORE-std-en-US", //having trouble
                "CDA-2k19-data-en-US", //requested by Hari
                "CDA-2K19CORE-std-en-US", //had issue downloading update
                "CDA-WSRVC20H2-std-en-US", //had issue downloading update
                "CDA-W1019H2x86-ent-de-DE",
                "CDA-COS", // issues with CentOS, see PDSOPS-603 for more details
                "CDA-FEDS30",
                "CDA-FEDS31",
                "CDA-FEDW30",
                "CDA-FEDW31",
                "CDA-MAC", //since we cannot lock the Macs, we'll skip all of them
                "CDA-MAC1011",
                "CDA-MAC1012",
                "CDA-MAC1013",
                "CDA-MAC1100",
                "CDA-MAC1130",
                "CDA-MAC1140",
                "CDA-MAC1150",
                "CDA-MAC1151",
                "CDA-MAC10156",
                "CDA-MAC1160", //temporary
//            "CDA-ORL76", //these orl 7 machines won't be getting update. A lockupdates changes is in the works, once that is merged, then this will be unncessary
//            "CDA-ORL77",
//            "CDA-ORL78",
//            "CDA-ORL79",
                "CDA-ORL7UEK5", //no longer being updated, PDSOPS-335
                "CDA-ORL80-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-ORL81-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-ORL82-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-ORL83-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-ORL84-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-ORL85-en-US", //these machines don't like being pinned to minor version, so keeping these as is and making and 8X version
                "CDA-RHEL70",
                "CDA-RHEL71",
                "CDA-RHEL72",
                "CDA-RHEL73",
                "CDA-RHEL74",
                "CDA-RHEL75",
                "CDA-RHEL76",
                "CDA-RHEL77",
                "CDA-RHEL78",
                "CDA-RHEL79",
                "CDA-RHEL91-en-US",
                "CDA-ROCKY84", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-ROCKY85", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-ROCKY86", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-ROCKY87", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-ROCKY90", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-ROCKY91", // no pre-available command to lock version, skipping until we can determine if it possible to prevent upgrading
                "CDA-UBU1404",
                "CDA-UBU1604",
                "CDA-W10IPx64", // internal preview machine, refusing to update, not needed
                "CDA-WSRV1809",
                "CDA-WSRV1903",
                "CDA-WSRV1909",
                "CDA-WSRV2004",
//            "CDA-WSRVCSA" //having issues downloading updates, will investigate
//            "CDA-WSRVCSA", //temporary, having issue
//            "CDA-W10LTSB16x86", // temporary having issue
                "CDA-FEDW35"
        ]
    }

    static HashMap<OSTYPE, String> automationFolderByOSType = [
            (OSTYPE.WINDOWS): Config.getAutomationDir(),
            (OSTYPE.LINUX): "/opt/Interop",
            (OSTYPE.MAC): "/Applications" //this is NOT the automation dir in linux
    ]

    // Used to cleanup our files at the end of the RED_CONF step
    static HashMap<OSTYPE, String> nraLogFolderByOSType = [
            /*
                Windows NRA Dir is actually C:\Automation\NRA\Logs but some Win VMs have some old files stored in C:\Interop\NRA most likely present cuz it came from the base images.
                Also NRA log files for windows gets deleted as we take out the automation dir anyway.
            */
            (OSTYPE.WINDOWS): "C:\\Interop",
            (OSTYPE.LINUX): "/tmp/NRA",
            (OSTYPE.MAC): "/var/log/NRA"
    ]

 }
