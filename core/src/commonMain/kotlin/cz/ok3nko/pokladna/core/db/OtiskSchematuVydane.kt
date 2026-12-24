package cz.ok3nko.pokladna.core.db

/**
 * Otisky schématu **vydaných** verzí (docs/32 kap. 5.4): verze → objekt (`typ:název:tabulka`) → povolené otisky.
 * Generátor (`OtiskSchematuGenerator`) je jen přidá k reprodukovaným otiskům (nic navíc nelegalizuje; klíče vydané
 * verze musí přesně odpovídat `databases/N.db`). Mění se **jen při vydání**
 * (checklist `docs/21`); CI (`tools/ci/kontrola-otisku.sh`) ověří, že verze schématu každého tagu `v*` je tady klíčem
 * s neprázdnou mapou a že všechny otisky z `OtiskSchematuData.kt` v tagu jsou i v aktuálním souboru.
 * Vydáno: verze 1 = tag `v0.1.0` (19. 12. 2026, první produkční instalace), verze 2 = tag `v0.3.0` (24. 12. 2026,
 * roční mazání). Změna schématu jen novou verzí a migrací.
 */
internal val OTISKY_VYDANE: Map<Long, Map<String, Set<String>>> = mapOf(
    1L to mapOf(
        "index:certifikat_jeden_aktivni:certifikat" to setOf(
            "9ff8be6bbb9f1539e7ed26446acf8c37ccc1c6ffcd3c900662d454892810eb85",
        ),
        "index:cislo_jedna_rezervace:cislo_dokladu" to setOf(
            "5e56b78d07aca8f546e6a0f4db750a03c35aa501987a9aec3ac39eaf925bd70e",
        ),
        "index:cislo_pridelen:cislo_dokladu" to setOf(
            "667b9dc1506aa62129de6902dbf1b4befb1ef5a8301579d922713ad6aedc1254",
        ),
        "index:export_dat_rok:export_dat" to setOf(
            "ad00a36705d287be3eb315c1f3e94a57ff32a65a1c226d7a6e71cc6968cb215d",
        ),
        "index:pokus_jeden_bezici:pokus_odeslani" to setOf(
            "2fbc1ce8ea1cd77728b3ce1d7e9535e9f77cc0e3da258cbe0331f76abb3f8e62",
        ),
        "index:pokus_jeden_prvni:pokus_odeslani" to setOf(
            "1f3a92586d11b586f1d0e21e74ef5f3f1c27b203f4afc0916a146f2919604086",
        ),
        "index:pokus_prijato:pokus_odeslani" to setOf(
            "fa5436ade047e74c7572e5cb03b87e5a8c3bb84a9ea81294477bb8265c74f726",
        ),
        "index:pokus_trzba:pokus_odeslani" to setOf(
            "46f8f59d4fa2682cfa1f1932db4333c1d1c4182540c23a0ff5b61bdfa1b5a4e7",
        ),
        "index:predvolba_poradi:predvolba" to setOf(
            "a96abbd71efaaeacfe719f3fc7c464309df24947407fb36af85c3e91ccbfb3b3",
        ),
        "index:sqlite_autoindex_certifikat_1:certifikat" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_certifikat_2:certifikat" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_ciselna_rada_1:ciselna_rada" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_cislo_dokladu_1:cislo_dokladu" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_cislo_dokladu_2:cislo_dokladu" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_nastaveni_1:nastaveni" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_pokus_odeslani_1:pokus_odeslani" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_polozka_1:polozka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_rezervace_polozka_1:rezervace_polozka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_rezervace_qr_1:rezervace_qr" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_varovani_1:varovani" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_vydana_uctenka_1:vydana_uctenka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:trzba_bez_vazby:trzba" to setOf(
            "246e11dae0509937383e2ce60ca32742ebc9fd0b0c1d1a0c7b70e64a3b4fbc46",
        ),
        "index:trzba_cas:trzba" to setOf(
            "ad90b6c3d87c1293fa8ba6a6b2969b62ef4fe9a416808b820187c114d702459c",
        ),
        "index:trzba_fronta:trzba" to setOf(
            "897d010ab5e152fecb4633f509df41d50cd308387bd0d991a81df96a971ecb82",
        ),
        "index:trzba_odmitnute:trzba" to setOf(
            "bee4d4c113c3cc023e96ee4bb80a1ebb6e05e1931877dfc2a92b7a663d4ec437",
        ),
        "index:trzba_porad_cis:trzba" to setOf(
            "51ef1379d49e21a7a3f6376e42b9cba8b5b23682053b0fabdd5524a596aeccd1",
        ),
        "index:trzba_storna:trzba" to setOf(
            "ce4278b908b6ec3c2d7b8e1311fcb271baba41a1cd5f87bab479770d10a80da5",
        ),
        "index:udalost_typ:udalost" to setOf(
            "bf4831e0f8d050a337bb99a5ca00f834e89edece7e692d7c9fd1fdd2e7f33845",
        ),
        "table:certifikat:certifikat" to setOf(
            "fa741f47ed303077e88ea4a3f63a30e11ba56e4a52f3041850e785e42ae67ae3",
        ),
        "table:ciselna_rada:ciselna_rada" to setOf(
            "7f885ee3b7858061063dc8292eb7a618c9c5c5888895f7e102431c5450a7f216",
        ),
        "table:cislo_dokladu:cislo_dokladu" to setOf(
            "cfeb97ecd5a4c7f27be3424995dac9a38786c0bb80b0b1864523a9bbce169e32",
        ),
        "table:db_info:db_info" to setOf(
            "f4d5704c1da71f6bfc5cfff47ea503f11fb45162f24b7dd5b2c3d35362c8d1e9",
        ),
        "table:export_dat:export_dat" to setOf(
            "bed231149b8bd654450eed416298ad01c8fe17d8cb469cf11fba716861dffa40",
        ),
        "table:nastaveni:nastaveni" to setOf(
            "bb49f152e770a3726d371f7b1f70405b43962b7bc86578cad80a38c1422fd9b2",
        ),
        "table:pokladna:pokladna" to setOf(
            "639f9c4cb362ec8b85f2614ea91de8b3137d165ea0cbcbef4ba27b061c5acdd0",
        ),
        "table:pokus_odeslani:pokus_odeslani" to setOf(
            "785a0bdf8e138bf932d9697014d96a05d631930d6f28a1a0768ba3b6110b93e1",
        ),
        "table:polozka:polozka" to setOf(
            "500b9be51bd584267fe2ad5b13d1f3e8cf3526515ef32212f33df705fe6949a8",
        ),
        "table:predvolba:predvolba" to setOf(
            "c5fcb41809aacd0cd9ce735823a8c2120831163ea9c94b71695cb395dc441344",
        ),
        "table:prodejce:prodejce" to setOf(
            "ef45e2657e6cc885d38d8d06661c9defa2c2af1e21282e73c24c23c7a5f8619a",
        ),
        "table:rezervace_polozka:rezervace_polozka" to setOf(
            "615b2a9f41c044731bb01f01f72b9ed452cad4fcc40d6cd989fbf6ecc3afffbc",
        ),
        "table:rezervace_qr:rezervace_qr" to setOf(
            "23c11aff71019142e1fd7294cf91e025026fe64378f4cba0be5320bd07a19067",
        ),
        "table:sqlite_sequence:sqlite_sequence" to setOf(
            "4cb1eaf14467f226196148cb5688569660cb290d414bae4c1c450b149b62befd",
        ),
        "table:trzba:trzba" to setOf(
            "990d57688f68fc9b2c01e8ce57db96c76eae3b1a0487c4341de40efe0bceb5d2",
        ),
        "table:udalost:udalost" to setOf(
            "c95c28e99382ddbc6dc2cdaf5b84bc544c1c45152b50006e9e2990fdbb7954d7",
        ),
        "table:uzaverka:uzaverka" to setOf(
            "cb7a8e62e64a5c0549214c226426e1a315942d7a682e76ccc4c876e3913f9564",
        ),
        "table:varovani:varovani" to setOf(
            "6417de2c158b4129953f7225b4d6296b1d13874103c1ff02b4af5643258eba8c",
        ),
        "table:vydana_uctenka:vydana_uctenka" to setOf(
            "2af1c4ca262132d9b28a5cdee94308702bab8e591844b6e46bce2cb31aba9f4c",
        ),
        "trigger:certifikat_aktivace_audit:certifikat" to setOf(
            "2466d0ae9cd23078e57d870b4669c724d4bc17b9550072ce44ec94c6ca51860e",
        ),
        "trigger:certifikat_alias_presny:certifikat" to setOf(
            "55143a982b589ecd0b3dd38d1507e7ed7dc970b23217a50509617725a2c457b7",
        ),
        "trigger:certifikat_id_nemenne:certifikat" to setOf(
            "a054c3bb77b1ab36f3ec79391abab46a65ffdbfcdbfe2f202915c0752118b8e0",
        ),
        "trigger:certifikat_nemazat:certifikat" to setOf(
            "e75a1808b79b208039a92775dfffe5cfb331cebd5691a1b97c99b1387f828a81",
        ),
        "trigger:certifikat_nemenny:certifikat" to setOf(
            "2b8d46605ee28b552d0e8472f02a3a7abcf4c279e57cb8e305f5a0b94e388c44",
        ),
        "trigger:certifikat_prostredi:certifikat" to setOf(
            "a81eab9c327eada0563bf744cddf5dd7bd32e6a0c17a860844cf12aae51c90d4",
        ),
        "trigger:certifikat_vznik_neaktivni:certifikat" to setOf(
            "0bed1265ea9bcc5fc3bc10fa00fb568e2e52ee45124cac25e4781ffa2b0d3cb0",
        ),
        "trigger:cislo_identita_nemenna:cislo_dokladu" to setOf(
            "545e803054ab6bd16873d1d7a315621afc9365b1ffce39c37492e70a3b646614",
        ),
        "trigger:cislo_jen_plny:cislo_dokladu" to setOf(
            "fbc75825bb7908906a55e0f56d5db06122c7d181a0bcc069a7c1a8dcddd4c375",
        ),
        "trigger:cislo_konecny_stav:cislo_dokladu" to setOf(
            "1ed84e786f34cfc29d957eca988702a031ad23960d6d6756a7ce36bdc4b0809e",
        ),
        "trigger:cislo_nemazat:cislo_dokladu" to setOf(
            "bd92b6fee5d950fd5ad8be488cbb6a293f09bab8544f3ec02e61b0f791b1e5e6",
        ),
        "trigger:cislo_propadnuti_i:cislo_dokladu" to setOf(
            "308a5c36165cb5f92a51a48fa63798ba8c8acde014ee9b502b74a70af4314558",
        ),
        "trigger:cislo_propadnuti_u:cislo_dokladu" to setOf(
            "f9d169973b174ca6468f5022abca6b8ae7615fc3be64be23321c99bc01e1ba27",
        ),
        "trigger:cislo_z_rady:cislo_dokladu" to setOf(
            "16547c18c3cdcb0318e4150f4a59c037f2f13cdce4beddf26484642279b14154",
        ),
        "trigger:db_info_instalace_audit:db_info" to setOf(
            "c31c2bcb862d76479f2a84eff8baec44a84c363df3a025df4763575d00db634f",
        ),
        "trigger:db_info_instalace_spotreba:db_info" to setOf(
            "3b178b7e4044bba4d284f579bcc86c29683205e8dbaeb3872d87aa6973c1eb17",
        ),
        "trigger:db_info_jediny:db_info" to setOf(
            "ffed08195b86753e8cfbc913fd227790e0e607415c992d8f241ca1f0baaf3d21",
        ),
        "trigger:db_info_nemazat:db_info" to setOf(
            "8cbd56640c40aed5c04ad7782c7931961c8d31765eeee4103ed4434dea2ca8da",
        ),
        "trigger:db_info_nemenne:db_info" to setOf(
            "225ed4ab2920c9654c99d3587d1882ac0ee31ae42624dac0ef5d085748cf257e",
        ),
        "trigger:export_dat_doplneni:export_dat" to setOf(
            "b803b8612b06286825a9a67a034ca4096eed01f6975c5f8380c2a2e1f68f1d50",
        ),
        "trigger:export_dat_id_nemenne:export_dat" to setOf(
            "0731ed85e2376f05787bd580b39738653a528a4660702b98a9520bde790408d1",
        ),
        "trigger:export_dat_nemazat:export_dat" to setOf(
            "9ecb017e818800d207b37654c74f5a3d187f2a367262b997e5a54ac14b92ec4d",
        ),
        "trigger:export_dat_nemenny:export_dat" to setOf(
            "f0a3eae1c175b35d241d035defab3c892dbc1c93fa654083094c1f93f6f7f100",
        ),
        "trigger:export_dat_vznik:export_dat" to setOf(
            "85c1440314020dd012c4c93d7bbb4c69205b47602baf84fa4ee098e6075c5cc9",
        ),
        "trigger:pokladna_z_audit:pokladna" to setOf(
            "68de6b35f35ef766a68c769a71387d5a37b49f95eecd14c956e670603f6baf1d",
        ),
        "trigger:pokladna_z_audit_insert:pokladna" to setOf(
            "83c693ae6c346e1c8c7e281104ef14ced3af598bbd56cdf40db5ba8cd0cc1a90",
        ),
        "trigger:pokladna_z_insert:pokladna" to setOf(
            "0675fc82023fb0d6fb4cac71a66f1131dc9ba641c310359f5dda3dcbc47fdf1a",
        ),
        "trigger:pokladna_z_update:pokladna" to setOf(
            "7c5be466b9e5a8e62bf26c560b89d367bfce06a71a77cc49d9e4e1c7ae9e7f04",
        ),
        "trigger:pokus_hlavicka_nemenna:pokus_odeslani" to setOf(
            "66e133c282aac662c74acaa927f4f8c5aaff5390db782fc712387c44d2e05e4d",
        ),
        "trigger:pokus_id_nemenne:pokus_odeslani" to setOf(
            "117d2a981c7988a82c1326fbb605f7797bdb9c9d9114c276e30426016f012f16",
        ),
        "trigger:pokus_konecny:pokus_odeslani" to setOf(
            "ea48e810935c2e5f01b67cb5b67378447d71cc9882bc1c5f55dc1f4bf4e4d969",
        ),
        "trigger:pokus_nemazat:pokus_odeslani" to setOf(
            "e2b4b90c54a4d1bc6f011d6cb8e332c5b186d2fa769060ee684b67171a58eb1c",
        ),
        "trigger:pokus_spoustec_i:pokus_odeslani" to setOf(
            "d4436ca9e1cfe7a7a6f54594c2b46756f31b58b73c08c129acf243b4ade23194",
        ),
        "trigger:pokus_spoustec_u:pokus_odeslani" to setOf(
            "136c061a5475939fd0ea9ef9420ffcffea9ebafc5bdb475ed33592a8d915251c",
        ),
        "trigger:pokus_vysledek_i:pokus_odeslani" to setOf(
            "bb0884bde9c3f3bad5eae8545dbc377a8603cc0b1834f0395beaf16cbec22992",
        ),
        "trigger:pokus_vysledek_u:pokus_odeslani" to setOf(
            "5f157af1c2a8bb8ad783e1107ff1b6a2d258f7705b050cb4f36aa1bae8056f11",
        ),
        "trigger:pokus_vznik:pokus_odeslani" to setOf(
            "d2ebc8caaa72f3cf4b9763bb5329b563806f889877e06075d32d12042667a392",
        ),
        "trigger:polozka_id_nemenne:polozka" to setOf(
            "76d19cab7d265f7307453c35a09f29ab40248fbb37eacf0c1789fd371df5f356",
        ),
        "trigger:polozka_nemazat:polozka" to setOf(
            "777cfeaffd034477c646979e02aa17e3aae661cd7871fd23be22e45ba60c2f29",
        ),
        "trigger:polozka_nemenna:polozka" to setOf(
            "02e650edb692e2e1cb0146d94b43e3f25ecc2a1d214f595d6d95bf7b55ef7f65",
        ),
        "trigger:predvolba_id_nemenne:predvolba" to setOf(
            "e0d1b0ab07b5ddb92f55e7b68311532e867d6c4c75fc9a04e0308e6b6801d04c",
        ),
        "trigger:predvolba_nemazat:predvolba" to setOf(
            "1a8525563270c0675de1ac962e77ada8025631a6daa246c610efe4a132b52e70",
        ),
        "trigger:qr_po_restartu:udalost" to setOf(
            "996e8a9ebc6fc75f79b8af7a2e38790b32f9dc11935ed803d2ef243382e51a81",
        ),
        "trigger:rada_identita_nemenna:ciselna_rada" to setOf(
            "6916212f9564905fcf0c1f210619c4d897f450f25cb16b552b7344338f398641",
        ),
        "trigger:rada_jen_plny:ciselna_rada" to setOf(
            "5aa241a94a062947b9533560c10b2666e43ae45a7135bdaa635e83475c44ba3b",
        ),
        "trigger:rada_neklesa:ciselna_rada" to setOf(
            "c840ec301e8d32afdbc5b515b3a7f011403a3d43c36e84360098ddabdc282838",
        ),
        "trigger:rada_nemazat:ciselna_rada" to setOf(
            "ec97c22cfbcb8cf6405655abc8d9d0697c121af50b6edf2bc3b8fb75c5358f52",
        ),
        "trigger:rada_od_nuly:ciselna_rada" to setOf(
            "d74100c0360c6fcb274a673e3adf1a512b70b43bd1a504b8667c124b237909eb",
        ),
        "trigger:rada_po_jedne:ciselna_rada" to setOf(
            "2cca6bfca8bbad3295185080a2697c7e4dd2a441e8bf11af1482651906b1653c",
        ),
        "trigger:rada_z_prostredi:ciselna_rada" to setOf(
            "3fc5f8442b2be1acf0426612a51c3ffe154c377208cec9e4f7f1e11fd2fae180",
        ),
        "trigger:rezervace_polozka_kontrola:rezervace_polozka" to setOf(
            "e4f14b4125830ee1a79d3c976d80ef016116f66af71d6e3fa5929f02adb0175e",
        ),
        "trigger:rezervace_polozka_nemazat:rezervace_polozka" to setOf(
            "75572d7d209e5d67658338bcf1884c91051830744e33b4af1de8f0a62e6c8e96",
        ),
        "trigger:rezervace_polozka_nemenna:rezervace_polozka" to setOf(
            "0fba4277b0c7ab64ec2bab075e3b03b34e308475de121cd65410ee0007f5d4e9",
        ),
        "trigger:rezervace_polozka_vznik:rezervace_polozka" to setOf(
            "3966e7850ee219f8cc73eadfc1c3e8e215986a61352026121f7162816d79c4b3",
        ),
        "trigger:rezervace_qr_nemazat:rezervace_qr" to setOf(
            "800db6c3f82203758e8ed697ca03354013b1af4323adb90b0d3266366689ecc5",
        ),
        "trigger:rezervace_qr_nemenna:rezervace_qr" to setOf(
            "50d87101567bd3e6aa8da109afb8638812b7f0714e270f50b37bba0fda4e49f7",
        ),
        "trigger:rezervace_qr_vznik:rezervace_qr" to setOf(
            "7e91400d142a38d3174607024ceac3ee8176cbee9bbdced21386f7f0f8f27d50",
        ),
        "trigger:trzba_data_nemenna:trzba" to setOf(
            "7af27a238a8ba7b75f56b71c43ac247e4192e4035d249fac0cb938e95d4f6b61",
        ),
        "trigger:trzba_id_nemenne:trzba" to setOf(
            "d7a5f3220ee3cbd85dd4aa1cf5abeade3dd9a4183ef20b17adc4bb384be7cd82",
        ),
        "trigger:trzba_nemazat:trzba" to setOf(
            "b1927a29235562111e1ab7b9de27d91b1c1133063859559acb43155dcce28442",
        ),
        "trigger:trzba_odmitnuti:trzba" to setOf(
            "d0f076b939948afe94bfc52b675088200cda6262548314afbed86644d8b6e1bd",
        ),
        "trigger:trzba_platba_oprava:trzba" to setOf(
            "f90dd5ce1dc6209990d118f7b8c8b774120a0ed8e673a7b4cbe1c0d6d3e937e2",
        ),
        "trigger:trzba_potvrzena_konecna:trzba" to setOf(
            "117b86610b602166503f64c3e421d9f71e7b6c5ec08935dd5e5f21fee7b2b4a9",
        ),
        "trigger:trzba_potvrzeni:trzba" to setOf(
            "9d437c5aace10fdbeb844bccdc90641c57276efec71912c5c2530b2d279af60d",
        ),
        "trigger:trzba_potvrzeni_podpis:trzba" to setOf(
            "98f99beeca3656ae352f296b3832f5cef891322d72774762fb51e456d366da35",
        ),
        "trigger:trzba_shoda_cisla:trzba" to setOf(
            "ea3a9ac4a73a16ca81b87ea08dc7eaa6bb8364e0acbf31fdc3a65657d16e83d6",
        ),
        "trigger:trzba_storno:trzba" to setOf(
            "78e8f4f18f94c6dbf5f86293e97ba1ba016b3cab8d801be91ee66fbbf9473804",
        ),
        "trigger:trzba_vazba_nemenna:trzba" to setOf(
            "a6628ca37d74d74211f17c26f04c05d8ea4f262a441642f0987d16fd61efdd27",
        ),
        "trigger:trzba_vznik:trzba" to setOf(
            "ccb35d5bf4da3fb671734f04296db4329941adfe24431fa3031a7d9228d75cf9",
        ),
        "trigger:trzba_znovu_audit:trzba" to setOf(
            "382fa75f4c2a6fd9cc530924a4bc94b6e50e38edb83cfa4bcdf42f49fa530f14",
        ),
        "trigger:udalost_append_only_d:udalost" to setOf(
            "57fa133b11fe7fd465c6f4490a61609a34588f41ea1df56d600c39b99799e08d",
        ),
        "trigger:udalost_append_only_u:udalost" to setOf(
            "f3e737e9d06022b3aebd4664088c32976f1ae60d0c17c862fbfbceae3b011d8e",
        ),
        "trigger:udalost_certifikat_detail:udalost" to setOf(
            "4f1c1c1ba880bafb30c02185a982259355d52204a63feec8f086bc5011e26b65",
        ),
        "trigger:udalost_certifikat_rez:udalost" to setOf(
            "584c1b04424e4cb13458673a6a43bf39431ebf0cc17801ef5dfa28fec1029a73",
        ),
        "trigger:udalost_overeni_spojeni:udalost" to setOf(
            "473e6b7ea0dbe309bd2e04b93308c5bacf6b033fef3934d268fcef6237209f30",
        ),
        "trigger:udalost_typ_i:udalost" to setOf(
            "689a005f3d5ec5abd1c988dac3441ccbc10cdac3eceba657e8e944d2dfe48e83",
        ),
        "trigger:udalost_typ_u:udalost" to setOf(
            "58c9b2e55a9102afaac6242f11552fffc16d1712eb74e6825fa8fc61f8723e34",
        ),
        "trigger:uzaverka_navaznost:uzaverka" to setOf(
            "2ae142657ab6f3e4f0b15ad2dca2ef8d2e5f02cfa9e4662fc4aef1f9719b56d8",
        ),
        "trigger:uzaverka_nemazat:uzaverka" to setOf(
            "cb17fae19ceca996fbdb0b1733e5fa5c71c703fa5325cd0cc404732b05a12918",
        ),
        "trigger:uzaverka_nemenna:uzaverka" to setOf(
            "f9fc36fabe50a80de00087d55ce6150f4b873df46b2cf13229fdf6c0430d4c83",
        ),
        "trigger:varovani_nemazat:varovani" to setOf(
            "09322bfd54d448e094aaa412cc9d65ffb5884dcfe46ad330fb83ed8ccfe7b62e",
        ),
        "trigger:varovani_nemenne:varovani" to setOf(
            "78a600a652a4e59908e292ae1d085d8fd7f328c1e27af09b46fdc97e2e2caa18",
        ),
        "trigger:vydana_uctenka_nemazat:vydana_uctenka" to setOf(
            "6f7b45a5a82f95a19f256e98c8165f8da89102ef5e9ecd840ea045870648b0e1",
        ),
        "trigger:vydana_uctenka_nemenna:vydana_uctenka" to setOf(
            "23474ca69083e793555ccb1c2d50aa041150800313f61ddbf08063e5bd5867d0",
        ),
        "trigger:vydana_uctenka_popis_povinny:vydana_uctenka" to setOf(
            "665e77302ed32dc58e693d64fcf243ef2b64a92b049dea6136ca4055d085ffd1",
        ),
        "trigger:vydana_uctenka_popis_prvni:vydana_uctenka" to setOf(
            "70f8dc2ba11b42d533f8b545c66224a2ad39b1d27759bdfe6ca7fff038be71db",
        ),
        "trigger:vydana_uctenka_poradi:vydana_uctenka" to setOf(
            "3d1b3f82731e68b0a54f27b59140109a1d4221b6406d879e27a6f1ceb6408813",
        ),
    ),
    2L to mapOf(
        "index:certifikat_jeden_aktivni:certifikat" to setOf(
            "9ff8be6bbb9f1539e7ed26446acf8c37ccc1c6ffcd3c900662d454892810eb85",
        ),
        "index:cislo_jedna_rezervace:cislo_dokladu" to setOf(
            "5e56b78d07aca8f546e6a0f4db750a03c35aa501987a9aec3ac39eaf925bd70e",
        ),
        "index:cislo_pridelen:cislo_dokladu" to setOf(
            "667b9dc1506aa62129de6902dbf1b4befb1ef5a8301579d922713ad6aedc1254",
        ),
        "index:export_dat_rok:export_dat" to setOf(
            "ad00a36705d287be3eb315c1f3e94a57ff32a65a1c226d7a6e71cc6968cb215d",
        ),
        "index:pokus_jeden_bezici:pokus_odeslani" to setOf(
            "2fbc1ce8ea1cd77728b3ce1d7e9535e9f77cc0e3da258cbe0331f76abb3f8e62",
        ),
        "index:pokus_jeden_prvni:pokus_odeslani" to setOf(
            "1f3a92586d11b586f1d0e21e74ef5f3f1c27b203f4afc0916a146f2919604086",
        ),
        "index:pokus_prijato:pokus_odeslani" to setOf(
            "fa5436ade047e74c7572e5cb03b87e5a8c3bb84a9ea81294477bb8265c74f726",
        ),
        "index:pokus_trzba:pokus_odeslani" to setOf(
            "46f8f59d4fa2682cfa1f1932db4333c1d1c4182540c23a0ff5b61bdfa1b5a4e7",
        ),
        "index:predvolba_poradi:predvolba" to setOf(
            "a96abbd71efaaeacfe719f3fc7c464309df24947407fb36af85c3e91ccbfb3b3",
        ),
        "index:sqlite_autoindex_certifikat_1:certifikat" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_certifikat_2:certifikat" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_ciselna_rada_1:ciselna_rada" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_cislo_dokladu_1:cislo_dokladu" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_cislo_dokladu_2:cislo_dokladu" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_nastaveni_1:nastaveni" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_pokus_odeslani_1:pokus_odeslani" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_polozka_1:polozka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_rezervace_polozka_1:rezervace_polozka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_rezervace_qr_1:rezervace_qr" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_varovani_1:varovani" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:sqlite_autoindex_vydana_uctenka_1:vydana_uctenka" to setOf(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        ),
        "index:trzba_bez_vazby:trzba" to setOf(
            "246e11dae0509937383e2ce60ca32742ebc9fd0b0c1d1a0c7b70e64a3b4fbc46",
        ),
        "index:trzba_cas:trzba" to setOf(
            "ad90b6c3d87c1293fa8ba6a6b2969b62ef4fe9a416808b820187c114d702459c",
        ),
        "index:trzba_fronta:trzba" to setOf(
            "897d010ab5e152fecb4633f509df41d50cd308387bd0d991a81df96a971ecb82",
        ),
        "index:trzba_odmitnute:trzba" to setOf(
            "bee4d4c113c3cc023e96ee4bb80a1ebb6e05e1931877dfc2a92b7a663d4ec437",
        ),
        "index:trzba_porad_cis:trzba" to setOf(
            "51ef1379d49e21a7a3f6376e42b9cba8b5b23682053b0fabdd5524a596aeccd1",
        ),
        "index:trzba_storna:trzba" to setOf(
            "ce4278b908b6ec3c2d7b8e1311fcb271baba41a1cd5f87bab479770d10a80da5",
        ),
        "index:udalost_typ:udalost" to setOf(
            "bf4831e0f8d050a337bb99a5ca00f834e89edece7e692d7c9fd1fdd2e7f33845",
        ),
        "table:certifikat:certifikat" to setOf(
            "fa741f47ed303077e88ea4a3f63a30e11ba56e4a52f3041850e785e42ae67ae3",
        ),
        "table:ciselna_rada:ciselna_rada" to setOf(
            "7f885ee3b7858061063dc8292eb7a618c9c5c5888895f7e102431c5450a7f216",
        ),
        "table:cislo_dokladu:cislo_dokladu" to setOf(
            "cfeb97ecd5a4c7f27be3424995dac9a38786c0bb80b0b1864523a9bbce169e32",
        ),
        "table:db_info:db_info" to setOf(
            "f4d5704c1da71f6bfc5cfff47ea503f11fb45162f24b7dd5b2c3d35362c8d1e9",
        ),
        "table:export_dat:export_dat" to setOf(
            "bed231149b8bd654450eed416298ad01c8fe17d8cb469cf11fba716861dffa40",
        ),
        "table:nastaveni:nastaveni" to setOf(
            "bb49f152e770a3726d371f7b1f70405b43962b7bc86578cad80a38c1422fd9b2",
        ),
        "table:pokladna:pokladna" to setOf(
            "639f9c4cb362ec8b85f2614ea91de8b3137d165ea0cbcbef4ba27b061c5acdd0",
        ),
        "table:pokus_odeslani:pokus_odeslani" to setOf(
            "785a0bdf8e138bf932d9697014d96a05d631930d6f28a1a0768ba3b6110b93e1",
        ),
        "table:polozka:polozka" to setOf(
            "500b9be51bd584267fe2ad5b13d1f3e8cf3526515ef32212f33df705fe6949a8",
        ),
        "table:predvolba:predvolba" to setOf(
            "c5fcb41809aacd0cd9ce735823a8c2120831163ea9c94b71695cb395dc441344",
        ),
        "table:prodejce:prodejce" to setOf(
            "ef45e2657e6cc885d38d8d06661c9defa2c2af1e21282e73c24c23c7a5f8619a",
        ),
        "table:rezervace_polozka:rezervace_polozka" to setOf(
            "615b2a9f41c044731bb01f01f72b9ed452cad4fcc40d6cd989fbf6ecc3afffbc",
        ),
        "table:rezervace_qr:rezervace_qr" to setOf(
            "23c11aff71019142e1fd7294cf91e025026fe64378f4cba0be5320bd07a19067",
        ),
        "table:sqlite_sequence:sqlite_sequence" to setOf(
            "4cb1eaf14467f226196148cb5688569660cb290d414bae4c1c450b149b62befd",
        ),
        "table:trzba:trzba" to setOf(
            "990d57688f68fc9b2c01e8ce57db96c76eae3b1a0487c4341de40efe0bceb5d2",
        ),
        "table:udalost:udalost" to setOf(
            "c95c28e99382ddbc6dc2cdaf5b84bc544c1c45152b50006e9e2990fdbb7954d7",
        ),
        "table:uzaverka:uzaverka" to setOf(
            "cb7a8e62e64a5c0549214c226426e1a315942d7a682e76ccc4c876e3913f9564",
        ),
        "table:varovani:varovani" to setOf(
            "6417de2c158b4129953f7225b4d6296b1d13874103c1ff02b4af5643258eba8c",
        ),
        "table:vydana_uctenka:vydana_uctenka" to setOf(
            "2af1c4ca262132d9b28a5cdee94308702bab8e591844b6e46bce2cb31aba9f4c",
        ),
        "trigger:certifikat_aktivace_audit:certifikat" to setOf(
            "2466d0ae9cd23078e57d870b4669c724d4bc17b9550072ce44ec94c6ca51860e",
        ),
        "trigger:certifikat_alias_presny:certifikat" to setOf(
            "55143a982b589ecd0b3dd38d1507e7ed7dc970b23217a50509617725a2c457b7",
        ),
        "trigger:certifikat_id_nemenne:certifikat" to setOf(
            "a054c3bb77b1ab36f3ec79391abab46a65ffdbfcdbfe2f202915c0752118b8e0",
        ),
        "trigger:certifikat_nemazat:certifikat" to setOf(
            "e75a1808b79b208039a92775dfffe5cfb331cebd5691a1b97c99b1387f828a81",
        ),
        "trigger:certifikat_nemenny:certifikat" to setOf(
            "2b8d46605ee28b552d0e8472f02a3a7abcf4c279e57cb8e305f5a0b94e388c44",
        ),
        "trigger:certifikat_prostredi:certifikat" to setOf(
            "a81eab9c327eada0563bf744cddf5dd7bd32e6a0c17a860844cf12aae51c90d4",
        ),
        "trigger:certifikat_vznik_neaktivni:certifikat" to setOf(
            "0bed1265ea9bcc5fc3bc10fa00fb568e2e52ee45124cac25e4781ffa2b0d3cb0",
        ),
        "trigger:cislo_identita_nemenna:cislo_dokladu" to setOf(
            "545e803054ab6bd16873d1d7a315621afc9365b1ffce39c37492e70a3b646614",
        ),
        "trigger:cislo_jen_plny:cislo_dokladu" to setOf(
            "fbc75825bb7908906a55e0f56d5db06122c7d181a0bcc069a7c1a8dcddd4c375",
        ),
        "trigger:cislo_konecny_stav:cislo_dokladu" to setOf(
            "1ed84e786f34cfc29d957eca988702a031ad23960d6d6756a7ce36bdc4b0809e",
        ),
        "trigger:cislo_nemazat:cislo_dokladu" to setOf(
            "f7cc25fd447da887f8340a9a58e9149d3b9245c7185cfb2a48b87edfaa157246",
        ),
        "trigger:cislo_propadnuti_i:cislo_dokladu" to setOf(
            "308a5c36165cb5f92a51a48fa63798ba8c8acde014ee9b502b74a70af4314558",
        ),
        "trigger:cislo_propadnuti_u:cislo_dokladu" to setOf(
            "f9d169973b174ca6468f5022abca6b8ae7615fc3be64be23321c99bc01e1ba27",
        ),
        "trigger:cislo_z_rady:cislo_dokladu" to setOf(
            "16547c18c3cdcb0318e4150f4a59c037f2f13cdce4beddf26484642279b14154",
        ),
        "trigger:db_info_instalace_audit:db_info" to setOf(
            "c31c2bcb862d76479f2a84eff8baec44a84c363df3a025df4763575d00db634f",
        ),
        "trigger:db_info_instalace_spotreba:db_info" to setOf(
            "3b178b7e4044bba4d284f579bcc86c29683205e8dbaeb3872d87aa6973c1eb17",
        ),
        "trigger:db_info_jediny:db_info" to setOf(
            "ffed08195b86753e8cfbc913fd227790e0e607415c992d8f241ca1f0baaf3d21",
        ),
        "trigger:db_info_nemazat:db_info" to setOf(
            "8cbd56640c40aed5c04ad7782c7931961c8d31765eeee4103ed4434dea2ca8da",
        ),
        "trigger:db_info_nemenne:db_info" to setOf(
            "225ed4ab2920c9654c99d3587d1882ac0ee31ae42624dac0ef5d085748cf257e",
        ),
        "trigger:export_dat_doplneni:export_dat" to setOf(
            "b803b8612b06286825a9a67a034ca4096eed01f6975c5f8380c2a2e1f68f1d50",
        ),
        "trigger:export_dat_id_nemenne:export_dat" to setOf(
            "0731ed85e2376f05787bd580b39738653a528a4660702b98a9520bde790408d1",
        ),
        "trigger:export_dat_nemazat:export_dat" to setOf(
            "9ecb017e818800d207b37654c74f5a3d187f2a367262b997e5a54ac14b92ec4d",
        ),
        "trigger:export_dat_nemenny:export_dat" to setOf(
            "f0a3eae1c175b35d241d035defab3c892dbc1c93fa654083094c1f93f6f7f100",
        ),
        "trigger:export_dat_vznik:export_dat" to setOf(
            "85c1440314020dd012c4c93d7bbb4c69205b47602baf84fa4ee098e6075c5cc9",
        ),
        "trigger:pokladna_z_audit:pokladna" to setOf(
            "68de6b35f35ef766a68c769a71387d5a37b49f95eecd14c956e670603f6baf1d",
        ),
        "trigger:pokladna_z_audit_insert:pokladna" to setOf(
            "83c693ae6c346e1c8c7e281104ef14ced3af598bbd56cdf40db5ba8cd0cc1a90",
        ),
        "trigger:pokladna_z_insert:pokladna" to setOf(
            "0675fc82023fb0d6fb4cac71a66f1131dc9ba641c310359f5dda3dcbc47fdf1a",
        ),
        "trigger:pokladna_z_update:pokladna" to setOf(
            "7c5be466b9e5a8e62bf26c560b89d367bfce06a71a77cc49d9e4e1c7ae9e7f04",
        ),
        "trigger:pokus_hlavicka_nemenna:pokus_odeslani" to setOf(
            "66e133c282aac662c74acaa927f4f8c5aaff5390db782fc712387c44d2e05e4d",
        ),
        "trigger:pokus_id_nemenne:pokus_odeslani" to setOf(
            "117d2a981c7988a82c1326fbb605f7797bdb9c9d9114c276e30426016f012f16",
        ),
        "trigger:pokus_konecny:pokus_odeslani" to setOf(
            "ea48e810935c2e5f01b67cb5b67378447d71cc9882bc1c5f55dc1f4bf4e4d969",
        ),
        "trigger:pokus_nemazat:pokus_odeslani" to setOf(
            "e2b4b90c54a4d1bc6f011d6cb8e332c5b186d2fa769060ee684b67171a58eb1c",
        ),
        "trigger:pokus_spoustec_i:pokus_odeslani" to setOf(
            "d4436ca9e1cfe7a7a6f54594c2b46756f31b58b73c08c129acf243b4ade23194",
        ),
        "trigger:pokus_spoustec_u:pokus_odeslani" to setOf(
            "136c061a5475939fd0ea9ef9420ffcffea9ebafc5bdb475ed33592a8d915251c",
        ),
        "trigger:pokus_vysledek_i:pokus_odeslani" to setOf(
            "bb0884bde9c3f3bad5eae8545dbc377a8603cc0b1834f0395beaf16cbec22992",
        ),
        "trigger:pokus_vysledek_u:pokus_odeslani" to setOf(
            "5f157af1c2a8bb8ad783e1107ff1b6a2d258f7705b050cb4f36aa1bae8056f11",
        ),
        "trigger:pokus_vznik:pokus_odeslani" to setOf(
            "d2ebc8caaa72f3cf4b9763bb5329b563806f889877e06075d32d12042667a392",
        ),
        "trigger:polozka_id_nemenne:polozka" to setOf(
            "76d19cab7d265f7307453c35a09f29ab40248fbb37eacf0c1789fd371df5f356",
        ),
        "trigger:polozka_nemazat:polozka" to setOf(
            "777cfeaffd034477c646979e02aa17e3aae661cd7871fd23be22e45ba60c2f29",
        ),
        "trigger:polozka_nemenna:polozka" to setOf(
            "02e650edb692e2e1cb0146d94b43e3f25ecc2a1d214f595d6d95bf7b55ef7f65",
        ),
        "trigger:predvolba_id_nemenne:predvolba" to setOf(
            "e0d1b0ab07b5ddb92f55e7b68311532e867d6c4c75fc9a04e0308e6b6801d04c",
        ),
        "trigger:predvolba_nemazat:predvolba" to setOf(
            "1a8525563270c0675de1ac962e77ada8025631a6daa246c610efe4a132b52e70",
        ),
        "trigger:qr_po_restartu:udalost" to setOf(
            "996e8a9ebc6fc75f79b8af7a2e38790b32f9dc11935ed803d2ef243382e51a81",
        ),
        "trigger:rada_identita_nemenna:ciselna_rada" to setOf(
            "6916212f9564905fcf0c1f210619c4d897f450f25cb16b552b7344338f398641",
        ),
        "trigger:rada_jen_plny:ciselna_rada" to setOf(
            "5aa241a94a062947b9533560c10b2666e43ae45a7135bdaa635e83475c44ba3b",
        ),
        "trigger:rada_neklesa:ciselna_rada" to setOf(
            "c840ec301e8d32afdbc5b515b3a7f011403a3d43c36e84360098ddabdc282838",
        ),
        "trigger:rada_nemazat:ciselna_rada" to setOf(
            "b378828e4231ae7231547ec5484ee1d293f27beede37b5989cdba406c533f895",
        ),
        "trigger:rada_od_nuly:ciselna_rada" to setOf(
            "d74100c0360c6fcb274a673e3adf1a512b70b43bd1a504b8667c124b237909eb",
        ),
        "trigger:rada_po_jedne:ciselna_rada" to setOf(
            "2cca6bfca8bbad3295185080a2697c7e4dd2a441e8bf11af1482651906b1653c",
        ),
        "trigger:rada_smazany_rok:ciselna_rada" to setOf(
            "1e665c6c80b5a8227400d82e82eb833b46797bec57f3a814a193dab2719dc498",
        ),
        "trigger:rada_z_prostredi:ciselna_rada" to setOf(
            "3fc5f8442b2be1acf0426612a51c3ffe154c377208cec9e4f7f1e11fd2fae180",
        ),
        "trigger:rezervace_polozka_kontrola:rezervace_polozka" to setOf(
            "e4f14b4125830ee1a79d3c976d80ef016116f66af71d6e3fa5929f02adb0175e",
        ),
        "trigger:rezervace_polozka_nemazat:rezervace_polozka" to setOf(
            "75572d7d209e5d67658338bcf1884c91051830744e33b4af1de8f0a62e6c8e96",
        ),
        "trigger:rezervace_polozka_nemenna:rezervace_polozka" to setOf(
            "0fba4277b0c7ab64ec2bab075e3b03b34e308475de121cd65410ee0007f5d4e9",
        ),
        "trigger:rezervace_polozka_vznik:rezervace_polozka" to setOf(
            "3966e7850ee219f8cc73eadfc1c3e8e215986a61352026121f7162816d79c4b3",
        ),
        "trigger:rezervace_qr_nemazat:rezervace_qr" to setOf(
            "d81fab32fe334646ece02f389b540119b7f1b3eface58906fe4a43c459f18512",
        ),
        "trigger:rezervace_qr_nemenna:rezervace_qr" to setOf(
            "50d87101567bd3e6aa8da109afb8638812b7f0714e270f50b37bba0fda4e49f7",
        ),
        "trigger:rezervace_qr_vznik:rezervace_qr" to setOf(
            "7e91400d142a38d3174607024ceac3ee8176cbee9bbdced21386f7f0f8f27d50",
        ),
        "trigger:trzba_data_nemenna:trzba" to setOf(
            "7af27a238a8ba7b75f56b71c43ac247e4192e4035d249fac0cb938e95d4f6b61",
        ),
        "trigger:trzba_id_nemenne:trzba" to setOf(
            "d7a5f3220ee3cbd85dd4aa1cf5abeade3dd9a4183ef20b17adc4bb384be7cd82",
        ),
        "trigger:trzba_nemazat:trzba" to setOf(
            "9bc22125d75da603f098ba68efb327cf03a23e1f6160ca90aef6ebbabbc04ca6",
        ),
        "trigger:trzba_odmitnuti:trzba" to setOf(
            "d0f076b939948afe94bfc52b675088200cda6262548314afbed86644d8b6e1bd",
        ),
        "trigger:trzba_platba_oprava:trzba" to setOf(
            "f90dd5ce1dc6209990d118f7b8c8b774120a0ed8e673a7b4cbe1c0d6d3e937e2",
        ),
        "trigger:trzba_potvrzena_konecna:trzba" to setOf(
            "117b86610b602166503f64c3e421d9f71e7b6c5ec08935dd5e5f21fee7b2b4a9",
        ),
        "trigger:trzba_potvrzeni:trzba" to setOf(
            "9d437c5aace10fdbeb844bccdc90641c57276efec71912c5c2530b2d279af60d",
        ),
        "trigger:trzba_potvrzeni_podpis:trzba" to setOf(
            "98f99beeca3656ae352f296b3832f5cef891322d72774762fb51e456d366da35",
        ),
        "trigger:trzba_shoda_cisla:trzba" to setOf(
            "ea3a9ac4a73a16ca81b87ea08dc7eaa6bb8364e0acbf31fdc3a65657d16e83d6",
        ),
        "trigger:trzba_storno:trzba" to setOf(
            "78e8f4f18f94c6dbf5f86293e97ba1ba016b3cab8d801be91ee66fbbf9473804",
        ),
        "trigger:trzba_vazba_nemenna:trzba" to setOf(
            "a6628ca37d74d74211f17c26f04c05d8ea4f262a441642f0987d16fd61efdd27",
        ),
        "trigger:trzba_vznik:trzba" to setOf(
            "ccb35d5bf4da3fb671734f04296db4329941adfe24431fa3031a7d9228d75cf9",
        ),
        "trigger:trzba_znovu_audit:trzba" to setOf(
            "382fa75f4c2a6fd9cc530924a4bc94b6e50e38edb83cfa4bcdf42f49fa530f14",
        ),
        "trigger:udalost_append_only_d:udalost" to setOf(
            "57fa133b11fe7fd465c6f4490a61609a34588f41ea1df56d600c39b99799e08d",
        ),
        "trigger:udalost_append_only_u:udalost" to setOf(
            "f3e737e9d06022b3aebd4664088c32976f1ae60d0c17c862fbfbceae3b011d8e",
        ),
        "trigger:udalost_certifikat_detail:udalost" to setOf(
            "4f1c1c1ba880bafb30c02185a982259355d52204a63feec8f086bc5011e26b65",
        ),
        "trigger:udalost_certifikat_rez:udalost" to setOf(
            "584c1b04424e4cb13458673a6a43bf39431ebf0cc17801ef5dfa28fec1029a73",
        ),
        "trigger:udalost_overeni_spojeni:udalost" to setOf(
            "473e6b7ea0dbe309bd2e04b93308c5bacf6b033fef3934d268fcef6237209f30",
        ),
        "trigger:udalost_rocni_mazani:udalost" to setOf(
            "0dc460a25cd26313eccbd10dcbdd15d760a0c34cce9fc3e6532e298cf29ab269",
        ),
        "trigger:udalost_typ_i:udalost" to setOf(
            "689a005f3d5ec5abd1c988dac3441ccbc10cdac3eceba657e8e944d2dfe48e83",
        ),
        "trigger:udalost_typ_u:udalost" to setOf(
            "58c9b2e55a9102afaac6242f11552fffc16d1712eb74e6825fa8fc61f8723e34",
        ),
        "trigger:uzaverka_navaznost:uzaverka" to setOf(
            "2ae142657ab6f3e4f0b15ad2dca2ef8d2e5f02cfa9e4662fc4aef1f9719b56d8",
        ),
        "trigger:uzaverka_nemazat:uzaverka" to setOf(
            "cb17fae19ceca996fbdb0b1733e5fa5c71c703fa5325cd0cc404732b05a12918",
        ),
        "trigger:uzaverka_nemenna:uzaverka" to setOf(
            "f9fc36fabe50a80de00087d55ce6150f4b873df46b2cf13229fdf6c0430d4c83",
        ),
        "trigger:varovani_nemazat:varovani" to setOf(
            "09322bfd54d448e094aaa412cc9d65ffb5884dcfe46ad330fb83ed8ccfe7b62e",
        ),
        "trigger:varovani_nemenne:varovani" to setOf(
            "78a600a652a4e59908e292ae1d085d8fd7f328c1e27af09b46fdc97e2e2caa18",
        ),
        "trigger:vydana_uctenka_nemazat:vydana_uctenka" to setOf(
            "6f7b45a5a82f95a19f256e98c8165f8da89102ef5e9ecd840ea045870648b0e1",
        ),
        "trigger:vydana_uctenka_nemenna:vydana_uctenka" to setOf(
            "23474ca69083e793555ccb1c2d50aa041150800313f61ddbf08063e5bd5867d0",
        ),
        "trigger:vydana_uctenka_popis_povinny:vydana_uctenka" to setOf(
            "665e77302ed32dc58e693d64fcf243ef2b64a92b049dea6136ca4055d085ffd1",
        ),
        "trigger:vydana_uctenka_popis_prvni:vydana_uctenka" to setOf(
            "70f8dc2ba11b42d533f8b545c66224a2ad39b1d27759bdfe6ca7fff038be71db",
        ),
        "trigger:vydana_uctenka_poradi:vydana_uctenka" to setOf(
            "3d1b3f82731e68b0a54f27b59140109a1d4221b6406d879e27a6f1ceb6408813",
        ),
    ),
)
