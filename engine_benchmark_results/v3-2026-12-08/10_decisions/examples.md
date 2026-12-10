# Example decisions

The first 2 rejected first proposals of each situation, engine and cause, by scenario ID (no other selection). Each step: the question and the answer the engine got (the simulated user's raw answer when it was blurred), then where the wanted menu stood in the engine's order (rank), its confidence and, for RL, the asked question's value, its rank by value and its probability.

## close_alternative / decision_tree / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**close_alternative-004** #0 (high certainty), wants 가라아게 카레

1. Do you feel like having something chewy? -> no [rank 126, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> no [rank 178, confidence 1.0; positive_decision_value]
3. Do you feel like having Western food? -> no [rank 86, confidence 0.9885; positive_decision_value]
4. Do you feel like having Chinese food? -> no [rank 56, confidence 0.9923; positive_decision_value]
5. Do you feel like having Japanese food? -> yes [rank 38, confidence 0.9615; positive_decision_value]
6. Do you feel like having a rice-based dish? -> yes [rank 28, confidence 0.9622; positive_decision_value]
7. Do you feel like having something fried? -> yes [rank 10, confidence 0.9402; positive_decision_value]
8. Do you feel like having a dish centered on pork? -> no [rank 4, confidence 0.9346; positive_decision_value]
- proposes 텐동: rejected [rank 3, confidence 0.9427; question_cost_exceeds_value]

**close_alternative-004** #1 (high certainty), wants 가라아게 카레

1. Do you feel like having something chewy? -> no [rank 126, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> no [rank 178, confidence 1.0; positive_decision_value]
3. Do you feel like having Western food? -> no [rank 86, confidence 0.9885; positive_decision_value]
4. Do you feel like having Chinese food? -> no [rank 56, confidence 0.9923; positive_decision_value]
5. Do you feel like having Japanese food? -> yes [rank 38, confidence 0.9615; positive_decision_value]
6. Do you feel like having a rice-based dish? -> yes [rank 28, confidence 0.9622; positive_decision_value]
7. Do you feel like having something fried? -> yes [rank 10, confidence 0.9402; positive_decision_value]
8. Do you feel like having a dish centered on pork? -> no [rank 4, confidence 0.9346; positive_decision_value]
- proposes 텐동: rejected [rank 3, confidence 0.9427; question_cost_exceeds_value]

## close_alternative / decision_tree / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**close_alternative-008** #0 (medium certainty), wants 비빔막국수

1. Do you feel like having something chewy? -> yes [rank 379, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 63, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 40, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> no [rank 24, confidence 0.9897; positive_decision_value]
5. Do you feel like having something tossed or mixed with seasonings? -> yes [rank 8, confidence 0.9893; positive_decision_value]
6. Do you feel like having a noodle dish? -> yes [rank 3, confidence 0.9851; positive_decision_value]
7. Do you feel like having something crunchy and crisp? -> no [rank 3, confidence 0.9841; positive_decision_value]
8. Do you feel like having something spicy? -> yes [rank 3, confidence 0.932; positive_decision_value]
- proposes 비빔냉면: rejected [rank 2, confidence 0.8979; question_cost_exceeds_value]

**close_alternative-008** #1 (medium certainty), wants 비빔막국수

1. Do you feel like having something chewy? -> yes [rank 379, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 63, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 40, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> no [rank 24, confidence 0.9897; positive_decision_value]
5. Do you feel like having something tossed or mixed with seasonings? -> yes [rank 8, confidence 0.9893; positive_decision_value]
6. Do you feel like having a noodle dish? -> yes [rank 3, confidence 0.9851; positive_decision_value]
7. Do you feel like having something crunchy and crisp? -> any (raw no) [rank 3, confidence 0.9841; positive_decision_value]
8. Do you feel like having something tangy? -> yes [rank 3, confidence 0.9841; positive_decision_value]
- proposes 쫄면: rejected [rank 3, confidence 0.936; question_cost_exceeds_value]

## close_alternative / decision_tree / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**close_alternative-001** #0 (high certainty), wants 부대찌개

1. Do you feel like having Korean food? -> yes [rank 298, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> yes [rank 73, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 178, confidence 0.9845; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 59, confidence 0.958; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 41, confidence 0.9291; positive_decision_value]
6. Do you feel like having a noodle dish? -> no [rank 51, confidence 0.89; positive_decision_value]
7. Do you feel like having a rice-based dish? -> probably_yes [rank 66, confidence 0.888; positive_decision_value]
8. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 79, confidence 0.8848; positive_decision_value]
9. Do you feel like having a dish centered on pork? -> probably_yes [rank 67, confidence 0.8691; positive_decision_value]
10. Do you feel like having something boiled or blanched? -> yes [rank 48, confidence 0.8738; positive_decision_value]
- proposes (따로국밥)얼큰이수육국밥: rejected [rank 57, confidence 0.8643; question_cost_exceeds_value]

**close_alternative-001** #1 (high certainty), wants 부대찌개

1. Do you feel like having Korean food? -> yes [rank 298, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> yes [rank 73, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 178, confidence 0.9845; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 59, confidence 0.958; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 41, confidence 0.9291; positive_decision_value]
6. Do you feel like having a noodle dish? -> no [rank 51, confidence 0.89; positive_decision_value]
7. Do you feel like having a rice-based dish? -> probably_yes [rank 66, confidence 0.888; positive_decision_value]
8. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 79, confidence 0.8848; positive_decision_value]
9. Do you feel like having a dish centered on pork? -> probably_yes [rank 67, confidence 0.8691; positive_decision_value]
10. Do you feel like having something boiled or blanched? -> yes [rank 48, confidence 0.8738; positive_decision_value]
- proposes (따로국밥)얼큰이수육국밥: rejected [rank 57, confidence 0.8643; question_cost_exceeds_value]

## close_alternative / decision_tree / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**close_alternative-002** #0 (medium certainty), wants 훠궈

1. Do you feel like having something chewy? -> probably_yes [rank 401, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes (raw no) [rank 206, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 455, confidence 0.9863; positive_decision_value]
4. Do you feel like having something spicy? -> any (raw probably_yes) [rank 220, confidence 0.9664; positive_decision_value]
5. Do you feel like having a noodle dish? -> no [rank 220, confidence 0.9664; positive_decision_value]
6. Do you feel like having a rice-based dish? -> no [rank 194, confidence 0.976; positive_decision_value]
7. Do you feel like having a dish centered on chicken? -> any (raw no) [rank 160, confidence 0.9813; positive_decision_value]
8. Do you feel like having something filling? -> yes [rank 160, confidence 0.9813; positive_decision_value]
9. Do you feel like having something oily? -> probably_yes [rank 138, confidence 0.9224; positive_decision_value]
10. Do you feel like having a dish centered on pork? -> any [rank 129, confidence 0.8949; positive_decision_value]
11. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 129, confidence 0.8949; positive_decision_value]
12. Do you feel like having something boiled or blanched? -> yes [rank 174, confidence 0.9042; positive_decision_value]
13. Do you feel like having something salty? -> yes [rank 68, confidence 0.839; positive_decision_value]
14. Do you feel like having a dish centered on beef? -> any (raw yes) [rank 64, confidence 0.8224; positive_decision_value]
- proposes 순살감자탕: rejected [rank 64, confidence 0.8224; question_cost_exceeds_value]

**close_alternative-006** #0 (low certainty), wants 케이준순살강정(소)

1. Do you feel like having something chewy? -> probably_no [rank 101, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 258, confidence 1.0; positive_decision_value]
3. Do you feel like having a rice-based dish? -> no [rank 223, confidence 1.0; positive_decision_value]
4. Do you feel like having something simmered in broth? -> yes (raw no) [rank 165, confidence 0.9797; positive_decision_value]
5. Do you feel like having a vegetable-centered dish? -> no [rank 254, confidence 0.9796; positive_decision_value]
6. Do you feel like having a noodle dish? -> no [rank 181, confidence 0.9554; positive_decision_value]
7. Do you feel like having a dish centered on tofu? -> yes (raw no) [rank 152, confidence 0.9635; positive_decision_value]
8. Do you feel like having a dish centered on beef? -> no [rank 167, confidence 0.9532; positive_decision_value]
- proposes 순두부찌개: rejected [rank 140, confidence 0.943; question_cost_exceeds_value]

## close_alternative / rl / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**close_alternative-002** #1 (medium certainty), wants 훠궈

1. Do you feel like having Korean food? -> no [rank 410, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having Western food? -> no [rank 154, confidence 0.194; value 0.1395, value rank 2, p 0.9655]
3. Do you feel like having Japanese food? -> no [rank 35, confidence 0.1712; value 0.2369, value rank 2, p 0.8915]
4. Do you feel like having Southeast Asian food? -> no [rank 31, confidence 0.2929; value 0.3195, value rank 1, p 0.7089]
5. Do you feel like having a noodle dish? -> no [rank 25, confidence 0.354; value 0.4278, value rank 2, p 0.6578]
6. Do you feel like having something simmered in broth? -> yes [rank 14, confidence 0.5715; value 0.3316, value rank 2, p 0.9342]
- proposes 인도커리: rejected [rank 3, confidence 0.6358; p(propose) 0.9942]

**close_alternative-004** #0 (high certainty), wants 가라아게 카레

1. Do you feel like having Korean food? -> no [rank 31, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having Western food? -> no [rank 35, confidence 0.194; value 0.1395, value rank 2, p 0.9655]
3. Do you feel like having Japanese food? -> yes [rank 22, confidence 0.1712; value 0.2369, value rank 2, p 0.8915]
4. Do you feel like having something warm? -> yes [rank 23, confidence 0.3142; value 0.1803, value rank 2, p 0.7831]
5. Do you feel like having a noodle dish? -> no [rank 26, confidence 0.2222; value 0.1026, value rank 6, p 0.1579]
6. Do you feel like having a rice-based dish? -> yes [rank 15, confidence 0.1379; value 0.1239, value rank 1, p 0.932]
7. Do you feel like having something fried? -> yes [rank 5, confidence 0.256; value 0.0627, value rank 4, p 0.7799]
8. Do you feel like having a dish centered on pork? -> no [rank 3, confidence 0.2212; value 0.1445, value rank 1, p 0.9993]
- proposes 텐동: rejected [rank 2, confidence 0.2231; p(propose) 0.3348]

## close_alternative / rl / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**close_alternative-008** #1 (medium certainty), wants 비빔막국수

1. Do you feel like having Korean food? -> yes [rank 190, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> no [rank 136, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> yes [rank 18, confidence 0.2085; value 0.1721, value rank 2, p 0.7729]
4. Do you feel like having something warm? -> no [rank 10, confidence 0.3293; value 0.0946, value rank 3, p 0.9872]
5. Do you feel like having something with broth? -> any (raw no) [rank 4, confidence 0.5352; value 0.1992, value rank 1, p 1.0]
6. Do you feel like having something tossed or mixed with seasonings? -> yes [rank 4, confidence 0.5188; value 0.1086, value rank 1, p 0.4792]
7. Do you feel like having a noodle dish? -> yes [rank 3, confidence 0.5579; value 0.0763, value rank 2, p 0.7693]
- proposes 비빔냉면: rejected [rank 2, confidence 0.7268; p(propose) 0.7248]

**close_alternative-013** #0 (high certainty), wants 한강라면(진라면)

1. Do you feel like having Korean food? -> yes [rank 280, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> yes [rank 144, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having a dish centered on chicken? -> no [rank 65, confidence 0.2688; value 0.0796, value rank 2, p 0.1714]
4. Do you feel like having a dish centered on tofu? -> no [rank 56, confidence 0.2658; value 0.218, value rank 1, p 0.9634]
5. Do you feel like having something chewy? -> yes [rank 51, confidence 0.2001; value 0.1297, value rank 2, p 0.1724]
6. Do you feel like having something spicy? -> probably_yes [rank 42, confidence 0.2675; value 0.237, value rank 3, p 0.9829]
7. Do you feel like having a noodle dish? -> yes [rank 27, confidence 0.3619; value 0.0679, value rank 3, p 0.5078]
8. Do you feel like having something sweet? -> no [rank 9, confidence 0.2601; value 0.0243, value rank 2, p 0.273]
- proposes 라면: rejected [rank 4, confidence 0.5464; p(propose) 0.9998]

## close_alternative / rl / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**close_alternative-001** #0 (high certainty), wants 부대찌개

1. Do you feel like having Korean food? -> yes [rank 79, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> yes [rank 18, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having a dish centered on chicken? -> no [rank 10, confidence 0.2688; value 0.0796, value rank 2, p 0.1714]
4. Do you feel like having a dish centered on tofu? -> no [rank 8, confidence 0.2658; value 0.218, value rank 1, p 0.9634]
5. Do you feel like having a noodle dish? -> no [rank 109, confidence 0.2001; value 0.2141, value rank 1, p 0.8274]
6. Do you feel like having something chewy? -> yes [rank 126, confidence 0.2657; value 0.0929, value rank 1, p 0.998]
7. Do you feel like having something rich in umami? -> yes [rank 133, confidence 0.438; value 0.532, value rank 1, p 0.1975]
- proposes 순대국: rejected [rank 112, confidence 0.8669; p(propose) 0.9999]

**close_alternative-001** #1 (high certainty), wants 부대찌개

1. Do you feel like having Korean food? -> yes [rank 79, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> yes [rank 18, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having a dish centered on chicken? -> no [rank 10, confidence 0.2688; value 0.0796, value rank 2, p 0.1714]
4. Do you feel like having a dish centered on tofu? -> no [rank 8, confidence 0.2658; value 0.218, value rank 1, p 0.9634]
5. Do you feel like having a noodle dish? -> no [rank 109, confidence 0.2001; value 0.2141, value rank 1, p 0.8274]
6. Do you feel like having something chewy? -> yes [rank 126, confidence 0.2657; value 0.0929, value rank 1, p 0.998]
7. Do you feel like having something spicy? -> yes [rank 133, confidence 0.438; value 0.477, value rank 3, p 0.786]
- proposes 떡볶이: rejected [rank 97, confidence 0.5227; p(propose) 0.7097]

## close_alternative / rl / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**close_alternative-002** #0 (medium certainty), wants 훠궈

1. Do you feel like having Korean food? -> yes (raw no) [rank 410, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> yes [rank 381, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having a dish centered on tofu? -> no [rank 211, confidence 0.2688; value 0.084, value rank 1, p 0.1714]
4. Do you feel like having something spicy? -> any (raw probably_yes) [rank 293, confidence 0.203; value 0.2545, value rank 2, p 0.5799]
5. Do you feel like having a noodle dish? -> no [rank 332, confidence 0.3164; value 0.1398, value rank 1, p 0.9956]
6. Do you feel like having something chewy? -> probably_yes [rank 315, confidence 0.2388; value 0.1797, value rank 1, p 0.9999]
7. Do you feel like having a dish centered on chicken? -> any (raw no) [rank 347, confidence 0.7033; value 0.1471, value rank 1, p 0.99]
- proposes 순대국: rejected [rank 335, confidence 0.786; p(propose) 0.8774]

**close_alternative-002** #2 (medium certainty), wants 훠궈

1. Do you feel like having Korean food? -> no [rank 410, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having Western food? -> no [rank 154, confidence 0.194; value 0.1395, value rank 2, p 0.9655]
3. Do you feel like having Japanese food? -> no [rank 35, confidence 0.1712; value 0.2369, value rank 2, p 0.8915]
4. Do you feel like having Southeast Asian food? -> no [rank 31, confidence 0.2929; value 0.3195, value rank 1, p 0.7089]
5. Do you feel like having a noodle dish? -> no [rank 25, confidence 0.354; value 0.4278, value rank 2, p 0.6578]
6. Do you feel like having something simmered in broth? -> any (raw yes) [rank 14, confidence 0.5715; value 0.3316, value rank 2, p 0.9342]
7. Do you feel like having something fried? -> no [rank 13, confidence 0.4964; value 0.6806, value rank 1, p 1.0]
8. Do you feel like having something warm? -> any (raw yes) [rank 10, confidence 0.5379; value 0.2085, value rank 2, p 0.9995]
9. Do you feel like having a steamed or braised dish? -> no [rank 9, confidence 0.5151; value 0.184, value rank 1, p 0.4444]
10. Do you feel like having a vegetable-centered dish? -> probably_no [rank 9, confidence 0.4601; value 0.1033, value rank 2, p 0.9226]
11. Do you feel like having something grilled or roasted? -> no [rank 23, confidence 0.2069; value 0.1014, value rank 3, p 0.4694]
- proposes 마파두부: rejected [rank 21, confidence 0.208; p(propose) 0.615]

## in_menu / decision_tree / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**in_menu-005** #0 (medium certainty), wants 해물순두부&공기밥

1. Do you feel like having Korean food? -> yes [rank 128, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> probably_yes [rank 11, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 138, confidence 0.9863; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 72, confidence 0.9664; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 42, confidence 0.931; positive_decision_value]
6. Do you feel like having a dish centered on pork? -> no [rank 33, confidence 0.8907; positive_decision_value]
7. Do you feel like having a noodle dish? -> no [rank 27, confidence 0.9105; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> yes [rank 17, confidence 0.8919; positive_decision_value]
9. Do you feel like having a rice-based dish? -> yes [rank 3, confidence 0.9027; positive_decision_value]
10. Do you feel like having a dish centered on beef? -> any (raw no) [rank 2, confidence 0.8777; positive_decision_value]
11. Do you feel like having a dish centered on clams or shellfish? -> yes [rank 2, confidence 0.8777; positive_decision_value]
12. Do you feel like having a dish centered on eggs? -> no [rank 1, confidence 0.8398; positive_decision_value]
- proposes 바지락된장찌개(밥포함): rejected [rank 2, confidence 0.8351; question_cost_exceeds_value]

**in_menu-005** #1 (medium certainty), wants 해물순두부&공기밥

1. Do you feel like having Korean food? -> yes [rank 128, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> probably_yes [rank 11, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 138, confidence 0.9863; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 72, confidence 0.9664; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 42, confidence 0.931; positive_decision_value]
6. Do you feel like having a dish centered on pork? -> no [rank 33, confidence 0.8907; positive_decision_value]
7. Do you feel like having a noodle dish? -> no [rank 27, confidence 0.9105; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> yes [rank 17, confidence 0.8919; positive_decision_value]
9. Do you feel like having a rice-based dish? -> yes [rank 3, confidence 0.9027; positive_decision_value]
10. Do you feel like having a dish centered on beef? -> no [rank 2, confidence 0.8777; positive_decision_value]
11. Do you feel like having a dish centered on clams or shellfish? -> yes [rank 3, confidence 0.8489; positive_decision_value]
12. Do you feel like having a dish centered on eggs? -> no [rank 2, confidence 0.8351; positive_decision_value]
- proposes 바지락된장찌개(밥포함): rejected [rank 2, confidence 0.8494; question_cost_exceeds_value]

## in_menu / decision_tree / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**in_menu-011** #2 (medium certainty), wants 생선튀김

1. Do you feel like having Korean food? -> yes [rank 411, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> yes (raw no) [rank 300, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 375, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> yes [rank 265, confidence 0.9897; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> no [rank 251, confidence 0.9815; positive_decision_value]
6. Do you feel like having a stir-fried dish? -> no [rank 165, confidence 0.9714; positive_decision_value]
7. Do you feel like having something oily? -> yes [rank 129, confidence 0.9566; positive_decision_value]
8. Do you feel like having something grilled or roasted? -> no [rank 101, confidence 0.9387; positive_decision_value]
9. Do you feel like having something fried? -> yes [rank 73, confidence 0.8885; positive_decision_value]
10. Do you feel like having a dish centered on chicken? -> no [rank 21, confidence 0.8986; positive_decision_value]
11. Do you feel like having a vegetable-centered dish? -> no [rank 5, confidence 0.8712; positive_two_question_value]
- proposes 해산물튀김: rejected [rank 3, confidence 0.8829; question_cost_exceeds_value]

**in_menu-018** #1 (low certainty), wants 데리마요치킨버거

1. Do you feel like having something chewy? -> no [rank 60, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> no [rank 68, confidence 1.0; positive_decision_value]
3. Do you feel like having Western food? -> yes [rank 63, confidence 0.9885; positive_decision_value]
4. Do you feel like having something creamy? -> probably_yes [rank 47, confidence 0.9787; positive_decision_value]
5. Do you feel like having something warm? -> yes [rank 38, confidence 0.974; positive_decision_value]
6. Do you feel like having something bread-based? -> yes [rank 26, confidence 0.9096; positive_decision_value]
7. Do you feel like having a dish centered on cheese? -> no [rank 9, confidence 0.8527; positive_decision_value]
8. Do you feel like having a dish centered on chicken? -> yes [rank 7, confidence 0.8701; positive_decision_value]
9. Do you feel like having something spicy? -> no [rank 4, confidence 0.8655; positive_two_question_value]
10. Do you feel like having something crunchy and crisp? -> any (raw probably_yes) [rank 3, confidence 0.8544; positive_decision_value]
11. Do you feel like having a dish centered on eggs? -> no [rank 3, confidence 0.8544; positive_decision_value]
- proposes 화이트어니언치킨버거: rejected [rank 2, confidence 0.8671; question_cost_exceeds_value]

## in_menu / decision_tree / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**in_menu-002** #0 (medium certainty), wants 해물찜

1. Do you feel like having something chewy? -> yes [rank 309, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 55, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 38, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> yes [rank 23, confidence 0.9897; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> yes (raw no) [rank 10, confidence 0.9815; positive_decision_value]
6. Do you feel like having something grilled or roasted? -> no [rank 45, confidence 0.972; positive_decision_value]
7. Do you feel like having a stir-fried dish? -> no [rank 29, confidence 0.9619; positive_decision_value]
8. Do you feel like having something boiled or blanched? -> probably_no [rank 18, confidence 0.8985; positive_decision_value]
9. Do you feel like having something fried? -> no [rank 14, confidence 0.8563; positive_decision_value]
10. Do you feel like having something soft and tender? -> probably_no [rank 9, confidence 0.8732; positive_decision_value]
11. Do you feel like having something with a smoky, flame-grilled flavor? -> any (raw no) [rank 6, confidence 0.8688; positive_decision_value]
12. Do you feel like having something filling? -> yes [rank 6, confidence 0.8688; positive_decision_value]
13. Do you feel like having a rice-based dish? -> yes (raw no) [rank 8, confidence 0.8384; positive_decision_value]
14. Do you feel like having something with broth? -> no [rank 54, confidence 0.8201; positive_decision_value]
15. Do you feel like having something tossed or mixed with seasonings? -> any (raw yes) [rank 51, confidence 0.8315; positive_decision_value]
16. Do you feel like having a dish centered on cheese? -> no [rank 51, confidence 0.8315; positive_decision_value]
17. Do you feel like having a vegetable-centered dish? -> yes (raw no) [rank 46, confidence 0.8304; positive_decision_value]
- proposes 돌솥비빔밥: rejected [rank 23, confidence 0.8207; question_cost_exceeds_value]

**in_menu-003** #1 (low certainty), wants 보쌈

1. Do you feel like having Korean food? -> yes [rank 248, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> no [rank 57, confidence 1.0; positive_decision_value]
3. Do you feel like having a rice-based dish? -> yes [rank 90, confidence 1.0; positive_decision_value]
4. Do you feel like having a stir-fried dish? -> no [rank 172, confidence 1.0; positive_decision_value]
5. Do you feel like having something simmered in broth? -> probably_no [rank 142, confidence 0.95; positive_decision_value]
6. Do you feel like having something tossed or mixed with seasonings? -> no [rank 104, confidence 0.9529; positive_decision_value]
7. Do you feel like having something with broth? -> yes (raw no) [rank 69, confidence 0.9063; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> any (raw no) [rank 144, confidence 0.8615; positive_decision_value]
9. Do you feel like having a dish centered on pork? -> yes [rank 144, confidence 0.8615; positive_decision_value]
10. Do you feel like having something boiled or blanched? -> yes [rank 48, confidence 0.8572; positive_decision_value]
11. Do you feel like having something spicy? -> no [rank 20, confidence 0.8491; positive_decision_value]
- proposes (따로국밥)수육국밥: rejected [rank 11, confidence 0.8527; question_cost_exceeds_value]

## in_menu / decision_tree / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**in_menu-002** #1 (medium certainty), wants 해물찜

1. Do you feel like having something chewy? -> yes [rank 309, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 55, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 38, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> yes [rank 23, confidence 0.9897; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> no [rank 10, confidence 0.9815; positive_decision_value]
6. Do you feel like having a stir-fried dish? -> yes (raw no) [rank 6, confidence 0.9714; positive_decision_value]
7. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 23, confidence 0.9626; positive_decision_value]
8. Do you feel like having a dish centered on chicken? -> any (raw no) [rank 19, confidence 0.92; positive_decision_value]
9. Do you feel like having a dish centered on octopus? -> no [rank 19, confidence 0.92; positive_decision_value]
10. Do you feel like having a rice-based dish? -> no [rank 27, confidence 0.9138; positive_decision_value]
11. Do you feel like having a noodle dish? -> no [rank 20, confidence 0.9234; positive_decision_value]
12. Do you feel like having something grilled or roasted? -> no [rank 16, confidence 0.931; positive_decision_value]
- proposes 순대볶음: rejected [rank 13, confidence 0.9203; question_cost_exceeds_value]

**in_menu-002** #2 (medium certainty), wants 해물찜

1. Do you feel like having something chewy? -> yes [rank 309, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 55, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 38, confidence 0.9845; positive_decision_value]
4. Do you feel like having something warm? -> yes [rank 23, confidence 0.9897; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> no [rank 10, confidence 0.9815; positive_decision_value]
6. Do you feel like having a stir-fried dish? -> no [rank 6, confidence 0.9714; positive_decision_value]
7. Do you feel like having something oily? -> yes (raw no) [rank 2, confidence 0.9566; positive_decision_value]
8. Do you feel like having something grilled or roasted? -> yes (raw no) [rank 15, confidence 0.9387; positive_decision_value]
9. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 38, confidence 0.9424; positive_decision_value]
10. Do you feel like having a dish centered on duck? -> no [rank 35, confidence 0.9188; positive_decision_value]
11. Do you feel like having a dish centered on fish? -> probably_no [rank 35, confidence 0.8938; positive_decision_value]
12. Do you feel like having a dish centered on beef? -> no [rank 43, confidence 0.8906; positive_decision_value]
13. Do you feel like having a dish centered on chicken? -> no [rank 39, confidence 0.8748; positive_decision_value]
14. Do you feel like having something soft and tender? -> probably_yes (raw probably_no) [rank 21, confidence 0.8848; positive_decision_value]
15. Do you feel like having Japanese food? -> no [rank 22, confidence 0.8752; positive_decision_value]
16. Do you feel like having a dish centered on cheese? -> no [rank 21, confidence 0.8755; positive_decision_value]
17. Do you feel like having a dish centered on lamb? -> no [rank 17, confidence 0.8838; positive_decision_value]
- proposes 곱창구이: rejected [rank 15, confidence 0.891; question_cost_exceeds_value]

## in_menu / rl / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**in_menu-002** #0 (medium certainty), wants 해물찜

1. Do you feel like having Korean food? -> yes [rank 239, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> no [rank 119, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> yes [rank 109, confidence 0.2085; value 0.1721, value rank 2, p 0.7729]
4. Do you feel like having something warm? -> yes [rank 39, confidence 0.3293; value 0.0946, value rank 3, p 0.9872]
5. Do you feel like having a stir-fried dish? -> no [rank 8, confidence 0.1693; value 0.2184, value rank 2, p 0.883]
6. Do you feel like having a dish centered on pork? -> yes (raw no) [rank 3, confidence 0.2472; value 0.167, value rank 3, p 0.8899]
- proposes 돼지고기구이: rejected [rank 5, confidence 0.3957; p(propose) 0.9767]

**in_menu-002** #2 (medium certainty), wants 해물찜

1. Do you feel like having Korean food? -> yes [rank 239, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> no [rank 119, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> yes [rank 109, confidence 0.2085; value 0.1721, value rank 2, p 0.7729]
4. Do you feel like having something warm? -> yes [rank 39, confidence 0.3293; value 0.0946, value rank 3, p 0.9872]
5. Do you feel like having a stir-fried dish? -> no [rank 8, confidence 0.1693; value 0.2184, value rank 2, p 0.883]
6. Do you feel like having a dish centered on pork? -> no [rank 3, confidence 0.2472; value 0.167, value rank 3, p 0.8899]
7. Do you feel like having something with a smoky, flame-grilled flavor? -> no [rank 5, confidence 0.5195; value 0.1615, value rank 1, p 0.7975]
- proposes 한입떡복이 세트: rejected [rank 2, confidence 0.7596; p(propose) 0.8031]

## in_menu / rl / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**in_menu-023** #1 (medium certainty), wants 양념치킨버거

1. Do you feel like having Korean food? -> probably_no [rank 417, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having a rice-based dish? -> no [rank 200, confidence 0.1226; value 0.1503, value rank 1, p 0.9423]
3. Do you feel like having something fried? -> yes [rank 43, confidence 0.1557; value 0.1394, value rank 6, p 0.1289]
4. Do you feel like having Japanese food? -> any (raw no) [rank 14, confidence 0.3156; value 0.4208, value rank 1, p 0.9923]
5. Do you feel like having a dish centered on chicken? -> yes [rank 12, confidence 0.4051; value 0.3537, value rank 1, p 0.4197]
- proposes 한입치킨 세트: rejected [rank 9, confidence 0.8758; p(propose) 0.9154]

**in_menu-024** #1 (low certainty), wants 간장치킨

1. Do you feel like having Korean food? -> yes [rank 223, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> any (raw no) [rank 171, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> no [rank 78, confidence 0.1631; value 0.272, value rank 1, p 1.0]
4. Do you feel like having a vegetable-centered dish? -> no [rank 152, confidence 0.1992; value 0.2074, value rank 1, p 0.9856]
5. Do you feel like having something grilled or roasted? -> any (raw no) [rank 75, confidence 0.3001; value 0.112, value rank 4, p 0.027]
6. Do you feel like having something warm? -> yes [rank 66, confidence 0.2645; value 0.0915, value rank 10, p 0.7924]
7. Do you feel like having a dish centered on chicken? -> yes [rank 55, confidence 0.1815; value 0.1043, value rank 2, p 0.8294]
- proposes 양념치킨: rejected [rank 15, confidence 0.4722; p(propose) 0.1378]

## in_menu / rl / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**in_menu-005** #0 (medium certainty), wants 해물순두부&공기밥

1. Do you feel like having Korean food? -> yes [rank 494, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> yes [rank 257, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something spicy? -> yes [rank 157, confidence 0.2688; value 0.0525, value rank 6, p 0.0331]
4. Do you feel like having something chewy? -> probably_yes [rank 174, confidence 0.2581; value 0.2272, value rank 3, p 0.8998]
5. Do you feel like having a dish centered on chicken? -> no [rank 246, confidence 0.5461; value 0.0974, value rank 2, p 0.8972]
6. Do you feel like having a vegetable-centered dish? -> no [rank 238, confidence 0.2186; value 0.2185, value rank 1, p 1.0]
7. Do you feel like having something sweet? -> no [rank 223, confidence 0.4542; value 0.4957, value rank 1, p 1.0]
- proposes 라면: rejected [rank 197, confidence 0.7297; p(propose) 0.8276]

**in_menu-005** #1 (medium certainty), wants 해물순두부&공기밥

1. Do you feel like having Korean food? -> yes [rank 494, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> yes [rank 257, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> probably_yes [rank 157, confidence 0.2688; value 0.0492, value rank 7, p 0.6197]
4. Do you feel like having something spicy? -> yes [rank 248, confidence 0.3569; value 0.4116, value rank 3, p 0.2604]
5. Do you feel like having a dish centered on chicken? -> no [rank 246, confidence 0.5461; value 0.0974, value rank 2, p 0.8972]
6. Do you feel like having a vegetable-centered dish? -> no [rank 238, confidence 0.2186; value 0.2185, value rank 1, p 1.0]
7. Do you feel like having something sweet? -> yes (raw no) [rank 223, confidence 0.4542; value 0.4957, value rank 1, p 1.0]
- proposes 떡볶이: rejected [rank 229, confidence 0.6843; p(propose) 1.0]

## in_menu / rl / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**in_menu-001** #0 (high certainty), wants 새우버거

1. Do you feel like having Korean food? -> no [rank 241, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having Western food? -> yes [rank 70, confidence 0.194; value 0.1395, value rank 2, p 0.9715]
3. Do you feel like having something bread-based? -> yes [rank 63, confidence 0.3442; value 0.371, value rank 1, p 0.934]
- proposes 통모짜치즈버거: rejected [rank 47, confidence 0.8426; p(propose) 0.813]

**in_menu-001** #1 (high certainty), wants 새우버거

1. Do you feel like having Korean food? -> no [rank 241, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having Western food? -> yes [rank 70, confidence 0.194; value 0.1395, value rank 2, p 0.9715]
3. Do you feel like having something bread-based? -> yes [rank 63, confidence 0.3442; value 0.371, value rank 1, p 0.934]
4. Do you feel like having a dish centered on chicken? -> no [rank 47, confidence 0.8426; value 0.0809, value rank 2, p 0.9217]
- proposes 통모짜치즈버거: rejected [rank 26, confidence 0.773; p(propose) 0.6774]

## multiple / decision_tree / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**multiple-002** #0 (medium certainty), wants 리조또, 치즈미트토마토파스타, 곱도리탕

1. Do you feel like having something chewy? -> yes [rank 118, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 153, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 75, confidence 0.9845; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 26, confidence 0.958; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> yes [rank 12, confidence 0.9291; positive_decision_value]
- proposes 국물닭발: rejected [rank 2, confidence 0.9324; question_cost_exceeds_value]

**multiple-002** #2 (medium certainty), wants 리조또, 치즈미트토마토파스타, 곱도리탕

1. Do you feel like having something chewy? -> yes [rank 118, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 153, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 75, confidence 0.9845; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 26, confidence 0.958; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> yes [rank 12, confidence 0.9291; positive_decision_value]
- proposes 국물닭발: rejected [rank 2, confidence 0.9324; question_cost_exceeds_value]

## multiple / decision_tree / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**multiple-007** #0 (high certainty), wants 양꼬치, 우거지해장국

1. Do you feel like having Korean food? -> yes [rank 322, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> probably_yes [rank 135, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 172, confidence 0.9863; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 46, confidence 0.9664; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 64, confidence 0.931; positive_decision_value]
6. Do you feel like having a dish centered on pork? -> no [rank 57, confidence 0.8907; positive_decision_value]
7. Do you feel like having a noodle dish? -> no [rank 46, confidence 0.9105; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> no [rank 37, confidence 0.8919; positive_decision_value]
9. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 29, confidence 0.9016; positive_decision_value]
10. Do you feel like having a rice-based dish? -> no [rank 33, confidence 0.9073; positive_decision_value]
11. Do you feel like having a dish centered on clams or shellfish? -> no [rank 28, confidence 0.917; positive_decision_value]
12. Do you feel like having a vegetable-centered dish? -> yes [rank 24, confidence 0.9218; positive_decision_value]
13. Do you feel like having a dish centered on beef? -> probably_yes [rank 4, confidence 0.8934; positive_decision_value]
- proposes 육개장: rejected [rank 3, confidence 0.8851; question_cost_exceeds_value]

**multiple-007** #1 (high certainty), wants 양꼬치, 우거지해장국

1. Do you feel like having Korean food? -> yes [rank 322, confidence 0.5; positive_decision_value]
2. Do you feel like having something chewy? -> probably_yes [rank 135, confidence 1.0; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 172, confidence 0.9863; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 46, confidence 0.9664; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no [rank 64, confidence 0.931; positive_decision_value]
6. Do you feel like having a dish centered on pork? -> no [rank 57, confidence 0.8907; positive_decision_value]
7. Do you feel like having a noodle dish? -> no [rank 46, confidence 0.9105; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> no [rank 37, confidence 0.8919; positive_decision_value]
9. Do you feel like having organ meats, such as beef or pork intestines? -> no [rank 29, confidence 0.9016; positive_decision_value]
10. Do you feel like having a rice-based dish? -> no [rank 33, confidence 0.9073; positive_decision_value]
11. Do you feel like having a dish centered on clams or shellfish? -> no [rank 28, confidence 0.917; positive_decision_value]
12. Do you feel like having a vegetable-centered dish? -> yes [rank 24, confidence 0.9218; positive_decision_value]
13. Do you feel like having a dish centered on beef? -> probably_yes [rank 4, confidence 0.8934; positive_decision_value]
- proposes 육개장: rejected [rank 3, confidence 0.8851; question_cost_exceeds_value]

## multiple / decision_tree / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**multiple-004** #0 (high certainty), wants 김밥, 한입강정 세트

1. Do you feel like having something chewy? -> probably_yes [rank 72, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 279, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 131, confidence 0.9863; positive_decision_value]
4. Do you feel like having something warm? -> probably_yes [rank 66, confidence 0.9918; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> no [rank 122, confidence 0.986; positive_decision_value]
6. Do you feel like having a dish centered on chicken? -> yes [rank 119, confidence 0.9794; positive_decision_value]
7. Do you feel like having something fried? -> yes [rank 34, confidence 0.9726; positive_decision_value]
8. Do you feel like having something sweet? -> yes [rank 29, confidence 0.9275; positive_decision_value]
9. Do you feel like having something spicy? -> probably_no [rank 23, confidence 0.8913; positive_decision_value]
10. Do you feel like having a dish centered on cheese? -> no [rank 22, confidence 0.8778; positive_decision_value]
11. Do you feel like having something tossed or mixed with seasonings? -> yes [rank 23, confidence 0.8839; positive_decision_value]
12. Do you feel like having a rice-based dish? -> yes [rank 26, confidence 0.8339; positive_decision_value]
- proposes 치킨 마요 덮밥: rejected [rank 58, confidence 0.8278; question_cost_exceeds_value]

**multiple-004** #1 (high certainty), wants 김밥, 한입강정 세트

1. Do you feel like having something chewy? -> probably_yes [rank 72, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 279, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> no [rank 131, confidence 0.9863; positive_decision_value]
4. Do you feel like having something warm? -> probably_yes [rank 66, confidence 0.9918; positive_decision_value]
5. Do you feel like having a dish centered on pork? -> no [rank 122, confidence 0.986; positive_decision_value]
6. Do you feel like having a dish centered on chicken? -> yes [rank 119, confidence 0.9794; positive_decision_value]
7. Do you feel like having something fried? -> yes [rank 34, confidence 0.9726; positive_decision_value]
8. Do you feel like having something sweet? -> yes [rank 29, confidence 0.9275; positive_decision_value]
9. Do you feel like having something spicy? -> probably_no [rank 23, confidence 0.8913; positive_decision_value]
10. Do you feel like having a dish centered on cheese? -> no [rank 22, confidence 0.8778; positive_decision_value]
11. Do you feel like having something tossed or mixed with seasonings? -> yes [rank 23, confidence 0.8839; positive_decision_value]
12. Do you feel like having a rice-based dish? -> yes [rank 26, confidence 0.8339; positive_decision_value]
- proposes 치킨 마요 덮밥: rejected [rank 58, confidence 0.8278; question_cost_exceeds_value]

## multiple / decision_tree / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**multiple-002** #1 (medium certainty), wants 리조또, 치즈미트토마토파스타, 곱도리탕

1. Do you feel like having something chewy? -> yes [rank 118, confidence 0.5; positive_decision_value]
2. Do you feel like having Korean food? -> yes [rank 153, confidence 0.9792; positive_decision_value]
3. Do you feel like having something simmered in broth? -> yes [rank 75, confidence 0.9845; positive_decision_value]
4. Do you feel like having something spicy? -> yes [rank 26, confidence 0.958; positive_decision_value]
5. Do you feel like having a dish centered on chicken? -> no (raw yes) [rank 12, confidence 0.9291; positive_decision_value]
6. Do you feel like having a noodle dish? -> yes [rank 101, confidence 0.89; positive_decision_value]
7. Do you feel like having something soft and tender? -> yes [rank 147, confidence 0.8717; positive_decision_value]
8. Do you feel like having a dish centered on tofu? -> no [rank 143, confidence 0.8427; positive_decision_value]
- proposes 장칼국수: rejected [rank 113, confidence 0.8527; question_cost_exceeds_value]

**multiple-003** #0 (low certainty), wants 에그인헬, 해물전골

1. Do you feel like having Korean food? -> no (raw yes) [rank 374, confidence 0.5; positive_decision_value]
2. Do you feel like having Western food? -> any (raw yes) [rank 55, confidence 1.0; positive_decision_value]
3. Do you feel like having something salty? -> yes [rank 55, confidence 1.0; positive_decision_value]
4. Do you feel like having a noodle dish? -> no [rank 99, confidence 0.9145; positive_decision_value]
5. Do you feel like having a rice-based dish? -> no [rank 64, confidence 0.8973; positive_decision_value]
6. Do you feel like having something bread-based? -> no [rank 48, confidence 0.911; positive_decision_value]
7. Do you feel like having something simmered in broth? -> yes [rank 17, confidence 0.9261; positive_decision_value]
8. Do you feel like having something with a pronounced spice aroma? -> yes [rank 13, confidence 0.9314; positive_decision_value]
9. Do you feel like having Southeast Asian food? -> any (raw no) [rank 17, confidence 0.9317; positive_decision_value]
10. Do you feel like having something tangy? -> yes [rank 17, confidence 0.9317; positive_decision_value]
- proposes 똠얌꿍: rejected [rank 10, confidence 0.9198; question_cost_exceeds_value]

## multiple / rl / early_stop

a wanted menu was ranked 2-5 when the engine proposed: it stopped asking too early

**multiple-021** #1 (low certainty), wants 팥칼국수, 초밥, 더블통새우버거

1. Do you feel like having something simmered in broth? -> yes [rank 108, confidence 0.0795; value 0.0379, value rank 10, p 0.0318]
2. Do you feel like having Korean food? -> yes [rank 76, confidence 0.204; value 0.0803, value rank 1, p 0.9941]
3. Do you feel like having something spicy? -> no [rank 64, confidence 0.2688; value 0.0525, value rank 6, p 0.0331]
4. Do you feel like having a dish centered on tofu? -> any (raw no) [rank 10, confidence 0.207; value 0.1272, value rank 2, p 0.3232]
5. Do you feel like having something with a nutty, savory flavor? -> yes [rank 8, confidence 0.25; value 0.1397, value rank 1, p 0.6816]
- proposes 들깨탕: rejected [rank 3, confidence 0.4514; p(propose) 0.1439]

**multiple-028** #0 (high certainty), wants 내장탕, 칠리새우, 매운돈카츠

1. Do you feel like having Korean food? -> yes [rank 181, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> yes [rank 38, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having a dish centered on chicken? -> no [rank 34, confidence 0.2688; value 0.0796, value rank 2, p 0.1714]
4. Do you feel like having a dish centered on tofu? -> no [rank 26, confidence 0.2658; value 0.218, value rank 1, p 0.9634]
5. Do you feel like having a noodle dish? -> no [rank 11, confidence 0.2001; value 0.2141, value rank 1, p 0.8274]
6. Do you feel like having something chewy? -> yes [rank 20, confidence 0.2657; value 0.1024, value rank 1, p 0.9986]
7. Do you feel like having something spicy? -> yes [rank 4, confidence 0.438; value 0.477, value rank 3, p 0.786]
- proposes 떡볶이: rejected [rank 4, confidence 0.5227; p(propose) 0.6896]

## multiple / rl / high_mean_similarity

the proposal's features are at least 0.95 similar to a wanted menu's on average: close overall, though a single feature can still differ

**multiple-009** #1 (low certainty), wants 잔치국수, 생선회, 인도커리

1. Do you feel like having something simmered in broth? -> yes [rank 199, confidence 0.0795; value 0.0379, value rank 10, p 0.0318]
2. Do you feel like having Korean food? -> yes [rank 85, confidence 0.204; value 0.0803, value rank 1, p 0.9941]
3. Do you feel like having something chewy? -> yes [rank 78, confidence 0.2688; value 0.0492, value rank 7, p 0.6197]
4. Do you feel like having something spicy? -> any (raw probably_yes) [rank 115, confidence 0.1537; value 0.182, value rank 7, p 0.3027]
5. Do you feel like having a noodle dish? -> yes [rank 91, confidence 0.2101; value 0.2225, value rank 1, p 0.9647]
- proposes 칼국수: rejected [rank 25, confidence 0.5369; p(propose) 0.9419]

**multiple-014** #0 (medium certainty), wants 된장찌개, 닭발, 마라떡볶이

1. Do you feel like having something chewy? -> no (raw yes) [rank 114, confidence 0.0795; value 0.0269, value rank 19, p 0.0097]
2. Do you feel like having Korean food? -> yes [rank 12, confidence 0.141; value 0.1146, value rank 7, p 0.8397]
3. Do you feel like having a vegetable-centered dish? -> no (raw yes) [rank 2, confidence 0.206; value 0.2508, value rank 1, p 0.9767]
4. Do you feel like having something simmered in broth? -> yes [rank 169, confidence 0.3193; value 0.1664, value rank 4, p 0.9883]
- proposes 순두부찌개: rejected [rank 75, confidence 0.8475; p(propose) 0.9891]

## multiple / rl / wrong_belief_conflict

no wanted menu in the top 5, and a raw answer contradicts the wanted menus' extracted features: the simulated user and the features disagree

**multiple-005** #0 (medium certainty), wants 참치마요 R&고기한접시세트, 생선탕, 치즈돈까스

1. Do you feel like having Korean food? -> yes [rank 84, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> any (raw yes) [rank 70, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> probably_yes [rank 134, confidence 0.1631; value 0.272, value rank 1, p 1.0]
4. Do you feel like having something oily? -> any (raw yes) [rank 179, confidence 0.2027; value 0.1548, value rank 1, p 0.8492]
5. Do you feel like having a stir-fried dish? -> no [rank 156, confidence 0.2469; value 0.0209, value rank 9, p 0.0241]
6. Do you feel like having something grilled or roasted? -> yes [rank 94, confidence 0.1701; value 0.1641, value rank 1, p 0.1217]
7. Do you feel like having a dish centered on pork? -> any (raw yes) [rank 24, confidence 0.4893; value 0.4481, value rank 1, p 0.9812]
8. Do you feel like having a dish centered on beef? -> probably_yes [rank 25, confidence 0.3981; value 0.1167, value rank 1, p 0.9869]
- proposes 소고기구이: rejected [rank 42, confidence 0.828; p(propose) 1.0]

**multiple-006** #0 (low certainty), wants 인도커리, 날치알김치볶음밥, 닭가슴살오븐구이

1. Do you feel like having Korean food? -> yes [rank 161, confidence 0.0795; value 0.0659, value rank 2, p 0.9459]
2. Do you feel like having something simmered in broth? -> no [rank 113, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something warm? -> yes [rank 48, confidence 0.2085; value 0.1717, value rank 3, p 0.2269]
4. Do you feel like having something chewy? -> yes [rank 32, confidence 0.3544; value 0.12, value rank 5, p 0.7672]
5. Do you feel like having a stir-fried dish? -> yes [rank 67, confidence 0.1693; value 0.2184, value rank 2, p 0.883]
6. Do you feel like having a dish centered on pork? -> no [rank 27, confidence 0.293; value 0.0301, value rank 2, p 0.9737]
7. Do you feel like having organ meats, such as beef or pork intestines? -> any (raw no) [rank 19, confidence 0.1285; value 0.0363, value rank 1, p 0.3864]
- proposes 해산물볶음: rejected [rank 20, confidence 0.1401; p(propose) 0.6542]

## multiple / rl / wrong_belief_inference

no wanted menu in the top 5, and no answer contradicts the features: the engine's own inference went wrong

**multiple-001** #0 (high certainty), wants 뚝배기제육&공기밥, 한입치킨 세트

1. Do you feel like having Korean food? -> yes [rank 132, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> no [rank 72, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> probably_yes [rank 81, confidence 0.2085; value 0.1721, value rank 2, p 0.7729]
4. Do you feel like having something warm? -> yes [rank 125, confidence 0.3192; value 0.1849, value rank 6, p 0.8912]
5. Do you feel like having something sweet? -> no [rank 32, confidence 0.5362; value 0.2877, value rank 1, p 0.2827]
6. Do you feel like having a dish centered on pork? -> yes [rank 88, confidence 0.397; value 0.4868, value rank 1, p 1.0]
- proposes 소금삼겹: rejected [rank 29, confidence 0.7182; p(propose) 0.9999]

**multiple-001** #1 (high certainty), wants 뚝배기제육&공기밥, 한입치킨 세트

1. Do you feel like having Korean food? -> yes [rank 132, confidence 0.0795; value 0.0659, value rank 2, p 0.9408]
2. Do you feel like having something simmered in broth? -> no [rank 72, confidence 0.1302; value 0.1093, value rank 1, p 0.8341]
3. Do you feel like having something chewy? -> probably_yes [rank 81, confidence 0.2085; value 0.1721, value rank 2, p 0.7729]
4. Do you feel like having something warm? -> yes [rank 125, confidence 0.3192; value 0.1849, value rank 6, p 0.8912]
5. Do you feel like having something spicy? -> yes [rank 32, confidence 0.5362; value 0.2709, value rank 2, p 0.5565]
6. Do you feel like having a dish centered on chicken? -> yes [rank 7, confidence 0.8343; value 0.2105, value rank 1, p 0.6946]
7. Do you feel like having something with a nutty, savory flavor? -> probably_no [rank 41, confidence 0.1473; value 0.0717, value rank 1, p 0.3977]
- proposes 닭갈비: rejected [rank 31, confidence 0.101; p(propose) 0.7103]

