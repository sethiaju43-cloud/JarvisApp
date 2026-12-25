package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** Hazri register: kaun-sa vaakya kis ustad ka. Koi patch kisi ka kaam chheene to build lal ho jaati hai. */
class JobDeskTest {
    private fun check(job: Ustad?, vararg lines: String) {
        for (s in lines) assertEquals(s, job, JobDesk.pick(s))
    }

    @Test fun reminderExpert() {
        check(
            Ustad.YAAD, "kal 5 baje office jaana hai yaad dilana", "main 9 baje market jaunga mujhe yad dila dena",
            "10 minute baad yaad dilao market jaana hai", "kal subah 7 baje wifi band karne ki yaad dilana"
        )
    }

    @Test fun todoExpert() {
        check(Ustad.TODO, "todo mein jodo volume kam karna", "mera todo dikhao")
    }

    @Test fun travelExpert() {
        check(Ustad.SAFAR, "bike se hyderabad jaana hai", "chennai se delhi train se jaana hai", "train se")
    }

    @Test fun infoExpert() {
        check(Ustad.JAANKARI, "ram kitni free hai", "storage kitni bachi hai")
    }

    @Test fun phoneFeatureExperts() {
        check(Ustad.SHANT, "quiet mode on karo", "क्वाइट मोड बंद करो")
        check(Ustad.SANDESH, "mere messages padho", "मेरे मैसेज पढ़ो", "notification padho")
        check(Ustad.DRIVING, "driving mode chalu karo")
    }

    @Test fun negationComesFirst() {
        check(Ustad.MANA, "torch band mat karo", "wifi on mat karo")
    }

    @Test fun managerStaysOutOfOthersWork() {
        check(
            null, "torch jalao", "wifi band karo", "volume kam karo", "youtube par gaana chalao",
            "udisa ka song play karo", "rahul ko call karo", "rahul ko message bhejo kal mumbai jaana hai",
            "yaad rakhna mera naam raj hai", "mera naam kya hai"
        )
    }
}
